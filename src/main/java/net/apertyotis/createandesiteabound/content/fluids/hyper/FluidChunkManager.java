package net.apertyotis.createandesiteabound.content.fluids.hyper;

import com.simibubi.create.foundation.utility.BlockFace;
import com.simibubi.create.foundation.utility.WorldAttached;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.apertyotis.createandesiteabound.CreateAndesiteAbound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/** Server-thread snapshot taken before block entity tickers run. Never holds chunks or block entities. */
@Mod.EventBusSubscriber(modid = CreateAndesiteAbound.MOD_ID)
public final class FluidChunkManager {
    private static final WorldAttached<FluidChunkManager> INSTANCES = new WorldAttached<>(level -> new FluidChunkManager());
    private final Long2ObjectOpenHashMap<FluidChunk> chunks = new Long2ObjectOpenHashMap<>();

    private final Set<NetworkState> pendingCleanup = new HashSet<>();
    private final LongSet cleanup = new LongOpenHashSet();
    private final LongSet rebuild = new LongOpenHashSet();
    private final Set<BlockFace> changedBorders = new HashSet<>();

    private enum Status { INACTIVE, INITIALIZING, ACTIVE }

    private final class FluidChunk {
        final LongSet pipes = new LongOpenHashSet();
        // Faces in adjacent chunks pointing into this one. Keep them even across a real unload.
        final Set<BlockFace> borders = new HashSet<>();
        final Set<NetworkState> networks = new HashSet<>();
        Status status = Status.INACTIVE;

        void update(boolean ticking) {
            Status next = !ticking ? Status.INACTIVE
                : status == Status.INACTIVE ? Status.INITIALIZING : Status.ACTIVE;
            if (status == next)
                return;
            // Also wake networks that skipped a dormant branch when it becomes available.
            if (status == Status.ACTIVE || next == Status.ACTIVE) {
                invalidateNetworks();
                changedBorders.addAll(borders);
                if (next == Status.ACTIVE)
                    rebuild.addAll(pipes);
            }
            status = next;
        }

        void invalidateNetworks() {
            if (networks.isEmpty())
                return;
            // Unwatch all chunks at once, even if several of them change status this tick.
            for (NetworkState state : networks.toArray(NetworkState[]::new)) {
                state.invalidate();
                unwatch(state, true);
            }
        }

        boolean unused() {
            return pipes.isEmpty() && borders.isEmpty() && networks.isEmpty();
        }
    }

    private FluidChunkManager() {}

    public static FluidChunkManager get(ServerLevel level) {
        return INSTANCES.get(level);
    }

    private static boolean canTick(ServerLevel level, long key) {
        var source = level.getChunkSource();
        if (!source.isPositionTicking(key) || !level.areEntitiesLoaded(key))
            return false;
        LevelChunk chunk = source.getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
        return chunk != null && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING);
    }

    public void beforeBlockEntities(ServerLevel level) {
        var iterator = Long2ObjectMaps.fastIterator(chunks);
        while (iterator.hasNext()) {
            var entry = iterator.next();
            FluidChunk chunk = entry.getValue();
            if (chunk.unused())
                iterator.remove();
            else
                chunk.update(canTick(level, entry.getLongKey()));
        }

        // Resolve faces only after every chunk has its new status, independent of iteration order.
        for (BlockFace face : changedBorders) {
            BlockPos pos = face.getPos();
            if (rebuild.contains(pos.asLong()) || !isActive(level, pos))
                continue;
            var pipe = PipelineHelper.getLoadedPipe(level, pos);
            if (pipe != null && pipe.canHaveFlowToward(pipe.blockEntity.getBlockState(), face.getFace()))
                rebuild.add(pos.asLong());
        }
        changedBorders.clear();
        if (!rebuild.isEmpty()) {
            PipelineHelper.rebuildPressure(level, rebuild);
            rebuild.clear();
        }
        // Most owners reset synchronously. Sweep the remaining ones even when the source
        // stopped ticking and no chunk changed status, including segments beyond pumps.
        if (!pendingCleanup.isEmpty())
            for (NetworkState state : pendingCleanup.toArray(NetworkState[]::new))
                unwatch(state, true);
        for (long key : cleanup) {
            FluidChunk chunk = chunks.get(key);
            if (chunk == null || chunk.status != Status.ACTIVE)
                continue;
            for (long packed : chunk.pipes)
                PipelineHelper.clearOrphanedFlows(level, BlockPos.of(packed));
        }
        cleanup.clear();
    }

    public void registerPipe(BlockPos pos) {
        FluidChunk chunk = chunks.computeIfAbsent(ChunkPos.asLong(pos), key -> new FluidChunk());
        if (!chunk.pipes.add(pos.asLong()))
            return;
        if (chunk.status == Status.ACTIVE)
            rebuild.add(pos.asLong());
        indexBorders(pos, true);
    }

    public void requestRebuild(BlockPos pos) {
        FluidChunk chunk = chunks.get(ChunkPos.asLong(pos));
        if (chunk != null && chunk.status == Status.ACTIVE && chunk.pipes.contains(pos.asLong()))
            rebuild.add(pos.asLong());
    }

    public void unregisterPipe(BlockPos pos) {
        FluidChunk chunk = chunks.get(ChunkPos.asLong(pos));
        if (chunk != null && chunk.pipes.remove(pos.asLong())) {
            rebuild.remove(pos.asLong());
            indexBorders(pos, false);
        }
    }

    // Index possible faces so changing a pipe's shape needs no new subscription. A neighbour
    // can be just a tank or an open end, with no FluidTransportBehaviour of its own.
    private void indexBorders(BlockPos pos, boolean add) {
        long origin = ChunkPos.asLong(pos);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            long target = ChunkPos.asLong(pos.relative(side));
            if (origin == target)
                continue;
            BlockFace face = new BlockFace(pos.immutable(), side);
            if (add)
                chunks.computeIfAbsent(target, key -> new FluidChunk()).borders.add(face);
            else {
                FluidChunk neighbour = chunks.get(target);
                if (neighbour != null)
                    neighbour.borders.remove(face);
                changedBorders.remove(face);
            }
        }
    }

    // 由于 mc 区块管理机制的复杂性，仅判断区块是否加载是完全不足的，需要确定是否 ticking block entity
    public static boolean isActive(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server))
            return true;
        long key = ChunkPos.asLong(pos);
        FluidChunk chunk = get(server).chunks.get(key);
        // Endpoints without pipes need not have a record until their first network reaches them.
        return chunk == null ? canTick(server, key) : chunk.status == Status.ACTIVE;
    }

    public boolean watch(ServerLevel level, long key, NetworkState state) {
        FluidChunk chunk = chunks.get(key);
        if (chunk == null) {
            chunk = new FluidChunk();
            if (canTick(level, key))
                chunk.status = Status.ACTIVE;
            chunks.put(key, chunk);
        }
        if (state.involvedChunks.add(key)) {
            state.pendingCleanup = pendingCleanup;
            chunk.networks.add(state);
        }
        return chunk.status == Status.ACTIVE;
    }

    public void unwatch(NetworkState state, boolean deferCleanup) {
        pendingCleanup.remove(state);
        state.pendingCleanup = null;
        if (deferCleanup)
            cleanup.addAll(state.involvedChunks);
        for (long key : state.involvedChunks) {
            FluidChunk chunk = chunks.get(key);
            if (chunk != null)
                chunk.networks.remove(state);
        }
        state.involvedChunks.clear();
    }

    @SubscribeEvent
    public static void onUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk))
            return;
        // Unload may be followed by a reload at the same coordinates between two snapshots.
        FluidChunkManager manager = get(level);
        FluidChunk old = manager.chunks.get(chunk.getPos().toLong());
        if (old == null)
            return;
        old.update(false);
        old.invalidateNetworks();
        for (long packed : old.pipes) {
            manager.rebuild.remove(packed);
            manager.indexBorders(BlockPos.of(packed), false);
        }
        old.pipes.clear();
    }
}
