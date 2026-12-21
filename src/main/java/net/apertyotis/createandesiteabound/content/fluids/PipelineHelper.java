package net.apertyotis.createandesiteabound.content.fluids;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.content.fluids.pump.PumpBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.utility.BlockFace;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.apertyotis.createandesiteabound.mixin.create.fluids.PipeConnectionAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

public class PipelineHelper {
    // The open end is serialized with the pipe, even when the output is in another chunk.
    public static void markPipeUnsaved(@Nullable Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server))
            return;
        LevelChunk chunk = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null)
            chunk.setUnsaved(true);
    }

    // Match PipeConnection's disk format, including a tank parked by wipePressure().
    public static boolean hasStoredOpenEnd(PipeConnection connection) {
        PipeConnectionAccessor accessor = (PipeConnectionAccessor) connection;
        return accessor.getSource().orElse(accessor.getPreviousSource().orElse(null)) instanceof OpenEndedPipe;
    }

    // Multi-source version of propagateChangedPipe for chunk transitions. Pressure is additive:
    // wipe the entire connected segment once before letting any of its pumps distribute again.
    // The caller supplies a scratch set that doubles as the visited set.
    static void rebuildPressure(ServerLevel level, LongSet seeds) {
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockFace> pumpSides = new HashSet<>();
        for (long packed : seeds)
            queue.add(BlockPos.of(packed));

        while (!queue.isEmpty()) {
            BlockPos pos = queue.remove();
            if (!FluidChunkManager.isActive(level, pos))
                continue;
            FluidTransportBehaviour pipe = getLoadedPipe(level, pos);
            if (pipe == null)
                continue;

            boolean pump = pipe.blockEntity instanceof PumpBlockEntity;
            if (!pump)
                pipe.wipePressure();
            for (Direction side : FluidPropagator.getPipeConnections(pipe.blockEntity.getBlockState(), pipe)) {
                // A pump in the initial batch must restart both sides, even with no speed change.
                if (pump)
                    pumpSides.add(new BlockFace(pos, side));
                BlockPos next = pos.relative(side);
                if (seeds.contains(next.asLong()) || !FluidChunkManager.isActive(level, next))
                    continue;
                FluidTransportBehaviour neighbour = getLoadedPipe(level, next);
                Direction opposite = side.getOpposite();
                if (neighbour == null || !neighbour.canHaveFlowToward(neighbour.blockEntity.getBlockState(), opposite))
                    continue;
                // Stop at other pumps. Their opposite segment was not wiped.
                if (neighbour.blockEntity instanceof PumpBlockEntity)
                    pumpSides.add(new BlockFace(next, opposite));
                else if (seeds.add(next.asLong()))
                    queue.add(next);
            }
        }

        for (BlockFace face : pumpSides) {
            FluidTransportBehaviour pipe = getLoadedPipe(level, face.getPos());
            if (pipe != null && pipe.blockEntity instanceof PumpBlockEntity pump)
                pump.updatePipesOnSide(face.getFace());
        }
    }

    // visited is only a set of candidates: other networks may have reused the same positions.
    public static void releaseFlows(Level level, Set<BlockPos> visited, NetworkState state) {
        for (BlockPos pos : visited)
            if (FluidChunkManager.isActive(level, pos))
                releaseFlows(level, pos, state);
    }

    static void clearOrphanedFlows(ServerLevel level, BlockPos pos) {
        releaseFlows(level, pos, null);
    }

    private static void releaseFlows(Level level, BlockPos pos, @Nullable NetworkState state) {
        FluidTransportBehaviour behaviour = getLoadedPipe(level, pos);
        if (behaviour == null || behaviour.interfaces == null)
            return;
        boolean changed = false;
        for (PipeConnection connection : behaviour.interfaces.values()) {
            PipeConnectionAccessor accessor = (PipeConnectionAccessor) connection;
            PipeConnection.Flow flow = accessor.getFlow().orElse(null);
            if (flow == null)
                continue;
            FlowEx owners = (FlowEx) flow;
            if (state == null ? owners.caa$isOrphaned()
                : owners.caa$detach(state) == FlowEx.DetachResult.LAST_OWNER_REMOVED) {
                accessor.setFlow(Optional.empty());
                changed = true;
            }
        }
        if (changed)
            behaviour.blockEntity.sendData();
    }

    // Compatibility path for pump updates and flows restored from NBT without runtime owners.
    public static void resetFrontPipeline(Level level, BlockFace start, FluidStack fluid) {
        Queue<BlockFace> frontier = new ArrayDeque<>();
        frontier.add(start);
        while (!frontier.isEmpty()) {
            BlockFace current = frontier.remove();
            if (!FluidChunkManager.isActive(level, current.getPos()))
                continue;
            FluidTransportBehaviour behaviour = getLoadedPipe(level, current.getPos());
            if (behaviour == null || behaviour.interfaces == null)
                continue;

            PipeConnection input = behaviour.interfaces.get(current.getFace());
            if (input == null)
                continue;
            if (fluid.isEmpty()) {
                fluid = input.getProvidedFluid();
                if (fluid.isEmpty())
                    return;
            }

            // Pressure may already have been wiped. Follow the old flow, not the new pressure.
            boolean changed = clearFlow(input, true, fluid);
            boolean shared = false;
            for (PipeConnection connection : behaviour.interfaces.values()) {
                if (connection == input)
                    continue;
                PipeConnection.Flow other = ((PipeConnectionAccessor) connection).getFlow().orElse(null);
                if (other != null && other.inbound && other.complete && other.fluid.isFluidEqual(fluid)
                    && !((FlowEx) other).caa$isOrphaned()) {
                    shared = true;
                    break;
                }
            }
            if (!shared) {
                for (PipeConnection connection : behaviour.interfaces.values()) {
                    if (connection != input && clearFlow(connection, false, fluid)) {
                        frontier.add(new BlockFace(current.getPos(), connection.side).getOpposite());
                        changed = true;
                    }
                }
            }
            if (changed)
                behaviour.blockEntity.sendData();
        }
    }

    private static boolean clearFlow(PipeConnection connection, boolean inbound, FluidStack fluid) {
        PipeConnectionAccessor accessor = (PipeConnectionAccessor) connection;
        PipeConnection.Flow flow = accessor.getFlow().orElse(null);
        if (flow == null || flow.inbound != inbound || !flow.fluid.isFluidEqual(fluid)
            || ((FlowEx) flow).caa$hasValidOwner())
            return false;
        accessor.setFlow(Optional.empty());
        return true;
    }

    // Cleanup must never load a chunk or instantiate a missing block entity.
    public static @Nullable FluidTransportBehaviour getLoadedPipe(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null)
            return null;
        var be = chunk.getBlockEntities().get(pos);
        if (!(be instanceof SmartBlockEntity pipe) || pipe.isRemoved() || pipe.isChunkUnloaded())
            return null;
        return pipe.getBehaviour(FluidTransportBehaviour.TYPE);
    }
}
