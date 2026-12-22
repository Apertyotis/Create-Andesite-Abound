package net.apertyotis.createandesiteabound.content.fluids.hyper;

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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

public class PipelineHelper {
    // 约等于 BlockEntity::setChanged，但不会触发比较器更新，也无需获取实例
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

    // 释放指定网络的所有 Flow
    public static void releaseFlows(Level level, Set<BlockPos> visited, NetworkState state) {
        for (BlockPos pos : visited)
            if (FluidChunkManager.isActive(level, pos))
                releaseFlows(level, pos, state);
    }

    static void clearOrphanedFlows(ServerLevel level, BlockPos pos) {
        releaseFlows(level, pos, null);
    }

    // 将指定管道 Flow 移除指定 NetworkState 引用，孤立的液流将被清除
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

    // 清理管道液流时，绝对不能加载任何已卸载区块或方块实体，否则可能损坏区块数据
    public static @Nullable FluidTransportBehaviour getLoadedPipe(Level level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null)
            return null;
        BlockEntity be = chunk.getBlockEntities().get(pos);
        if (!(be instanceof SmartBlockEntity pipe) || pipe.isRemoved() || pipe.isChunkUnloaded())
            return null;
        return pipe.getBehaviour(FluidTransportBehaviour.TYPE);
    }
}
