package net.apertyotis.createandesiteabound.content.fluids;

import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.utility.BlockFace;
import net.apertyotis.createandesiteabound.mixin.create.fluids.PipeConnectionAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.Queue;

public class PipelineHelper {
    /**
     * 动力泵收到后方的更新时，额外重置前方的液流<br>
     * 流体网络重置时，额外重置前方的液流<br>
     * 另外，传递流体网络更新时会擦除附近到动力泵为止的压力，Mixin 后擦除压力会同时清空液流<br>
     * @see FluidPropagator
     * @see net.apertyotis.createandesiteabound.mixin.create.fluids.pumps.PumpBlockEntityMixin
     * @see net.apertyotis.createandesiteabound.mixin.create.fluids.FluidNetworkMixin
     * @see net.apertyotis.createandesiteabound.mixin.create.fluids.PipeConnectionMixin
     */
    public static void resetFrontPipeline(Level level, BlockFace start, FluidStack fluid) {
        Queue<BlockFace> frontier = new ArrayDeque<>();
        frontier.add(start);
        while (!frontier.isEmpty()) {
            BlockFace current = frontier.remove();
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
                if (connection != input && connection.getProvidedFluid().isFluidEqual(fluid)) {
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
                behaviour.blockEntity.notifyUpdate();
        }
    }

    private static boolean clearFlow(PipeConnection connection, boolean inbound, FluidStack fluid) {
        PipeConnectionAccessor accessor = (PipeConnectionAccessor) connection;
        PipeConnection.Flow flow = accessor.getFlow().orElse(null);
        if (flow == null || flow.inbound != inbound || !flow.fluid.isFluidEqual(fluid))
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
