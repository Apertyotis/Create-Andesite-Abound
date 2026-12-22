package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.*;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.utility.BlockFace;
import com.simibubi.create.foundation.utility.Pair;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.compat.Mods;
import net.apertyotis.createandesiteabound.compat.lazytick.LazyTickConfig;
import net.apertyotis.createandesiteabound.content.fluids.hyper.FluidChunkManager;
import net.apertyotis.createandesiteabound.content.fluids.hyper.FlowEx;
import net.apertyotis.createandesiteabound.content.fluids.FluidTransportBehaviourEx;
import net.apertyotis.createandesiteabound.content.fluids.hyper.NetworkState;
import net.apertyotis.createandesiteabound.content.fluids.hyper.PipelineHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mixin(value = FluidNetwork.class, remap = false)
public abstract class FluidNetworkMixin {
    @Shadow
    FluidStack fluid;

    @Shadow
    protected abstract boolean isPresent(BlockFace location);

    @Shadow
    BlockFace start;

    @Shadow
    @Nullable
    protected abstract PipeConnection get(BlockFace location);

    @Shadow
    Level world;

    @Shadow
    public abstract void reset();

    @Shadow
    List<BlockFace> queued;

    @Shadow
    int transferSpeed;

    @Shadow
    Set<Pair<BlockFace, PipeConnection>> frontier;

    @Shadow
    @Nullable
    protected abstract FluidTransportBehaviour getFluidTransfer(BlockPos pos);

    @Shadow
    List<Pair<BlockFace, LazyOptional<IFluidHandler>>> targets;

    @Shadow
    Set<BlockPos> visited;

    @Shadow
    LazyOptional<IFluidHandler> source;

    @Shadow
    Map<BlockPos, WeakReference<FluidTransportBehaviour>> cache;

    @Unique
    private final Set<BlockFace> caa$targetFaces = new HashSet<>();

    @Unique
    private NetworkState caa$state;

    @Unique
    private boolean caa$watch(BlockPos pos) {
        return !(world instanceof ServerLevel server)
            || FluidChunkManager.get(server).watch(server, ChunkPos.asLong(pos), caa$state);
    }

    @Unique
    private SmartBlockEntity caa$blockEntity;

    @Inject(method = "getFluidTransfer", at = @At("RETURN"))
    private void cacheSelf(BlockPos pos, CallbackInfoReturnable<FluidTransportBehaviour> cir) {
        FluidTransportBehaviour behaviour = cir.getReturnValue();
        if (behaviour != null && start.getPos().equals(pos))
            caa$blockEntity = behaviour.blockEntity;
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void checkNetworkState(CallbackInfo ci) {
        if (caa$state != null) {
            if (caa$state.isValid())
                return;
            reset();
            ci.cancel();
            // manageFlows may already have replaced the invalid source flow this tick.
        }

        // Claim the source before Create's pauseBeforePropagation early return.
        PipeConnection first = isPresent(start) ? get(start) : null;
        PipeConnection.Flow input = first == null ? null : ((PipeConnectionAccessor) first).getFlow().orElse(null);
        if (input == null || !input.inbound)
            return; // Let Create count down the pump delay even while the source is dry.
        caa$state = new NetworkState();
        visited.add(start.getPos());
        ((FlowEx) input).caa$attach(caa$state);
        if (!caa$watch(start.getPos()) || !caa$watch(start.getConnectedPos())) {
            reset();
            ci.cancel();
        }
    }

    // 简化抽取逻辑
    @WrapOperation(
        method = "tick",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraftforge/fluids/FluidStack;EMPTY:Lnet/minecraftforge/fluids/FluidStack;",
            opcode = Opcodes.GETSTATIC,
            ordinal = 0
        )
    )
    private FluidStack directlyDrain(
        Operation<FluidStack> original,
        @Local(name = "flowSpeed") int flowSpeed,
        @Local(name = "action") IFluidHandler.FluidAction action,
        @Local(name = "handler") IFluidHandler handler,
        @Cancellable CallbackInfo ci
    ) {
        FluidStack toExtract = fluid.copy();
        if (toExtract.isEmpty()) {
            ci.cancel();
            return FluidStack.EMPTY;
        }
        toExtract.setAmount(flowSpeed);
        FluidStack extracted = handler.drain(toExtract, action);
        if (extracted.isEmpty())
            ci.cancel();
        return extracted;
    }

    // 取消原抽取逻辑
    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;getTanks()I"
        )
    )
    private int breakFindFluidLoop(IFluidHandler instance, Operation<Integer> original) {
        return 0;
    }

    /**
     * 阻止管道抽取 0mB 液体<br>
     * 详见 Create PR <a href="https://github.com/Creators-of-Create/Create/pull/10055">#10055</a>
     */
    @Definition(id = "flowSpeed", local = @Local(type = int.class, name = "flowSpeed"))
    @Expression("flowSpeed - ?")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int preventDrainZero(int original, @Cancellable CallbackInfo ci) {
        if (original <= 0)
            ci.cancel();
        return original;
    }

    // 重写网络液流动画维护逻辑，不再是每 gt 每个管道各自遍历每个开口
    // 而是在网络建立、网络重置时完成
    @SuppressWarnings("SameReturnValue")
    @Definition(id = "cycle", local = @Local(type = int.class, name = "cycle"))
    @Expression("cycle < ?")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean betterFluidNetwork(boolean original, @Cancellable CallbackInfo ci) {
        if (caa$state == null) {
            ci.cancel();
            return false;
        }
        PipeConnection first = isPresent(start) ? get(start) : null;
        if (first == null) {
            reset();
            ci.cancel();
            return false;
        }
        first.tickFlowProgress(world, start.getPos());
        FluidStack newFluid = first.getProvidedFluid();
        if (newFluid.isEmpty() || (!fluid.isEmpty() && !fluid.isFluidEqual(newFluid))) {
            reset();
            ci.cancel();
            return false;
        }
        fluid = newFluid;

        // 遍历网络结构
        for (int cycle = 0; cycle < 16; cycle++) {
            boolean shouldContinue = false;
            for (var iterator = queued.iterator(); iterator.hasNext();) {
                BlockFace blockFace = iterator.next();
                if (!isPresent(blockFace))
                    continue;
                FluidTransportBehaviour behaviour = getFluidTransfer(blockFace.getPos());
                PipeConnection connection = behaviour == null ? null : behaviour.getConnection(blockFace.getFace());
                if (connection != null) {
                    if (blockFace.equals(start)) {
                        int multi = Mods.CreateLazyTick.runIfInstalled(() ->
                            LazyTickConfig::getFluidDelayMax).orElse(1);
                        transferSpeed = (int) Math.max(1, connection.getPressure().get(true) / 2f) * 8 * multi;
                    }
                    frontier.add(Pair.of(blockFace, connection));
                }
                iterator.remove();
            }

            for (var iterator = frontier.iterator(); iterator.hasNext();) {
                Pair<BlockFace, PipeConnection> pair = iterator.next();
                BlockFace blockFace = pair.getFirst();
                PipeConnection connection = pair.getSecond();

                // A frontier entry can survive a tick and refer to a replaced pipe.
                FluidTransportBehaviour behaviour = isPresent(blockFace) ? getFluidTransfer(blockFace.getPos()) : null;
                if (behaviour == null || behaviour.getConnection(blockFace.getFace()) != connection) {
                    reset();
                    ci.cancel();
                    return false;
                }
                BlockPos filter = ((FluidTransportBehaviourEx) behaviour).caa$getFilterPos();
                if (filter != null && !caa$watch(filter)) {
                    iterator.remove();
                    continue;
                }
                if (!blockFace.equals(start) && (connection.comparePressure() > 0
                    || !behaviour.canPullFluidFrom(fluid, behaviour.blockEntity.getBlockState(), blockFace.getFace()))) {
                    iterator.remove();
                    continue;
                }

                boolean collision = false;
                List<PipeConnection> next = new ArrayList<>(5);
                for (PipeConnection adjacent : behaviour.interfaces.values()) {
                    // Check the entry face as well, even if it already has a flow.
                    if (adjacent != connection && adjacent.comparePressure() <= 0)
                        continue;
                    // Leave an inactive branch out of this traversal. Its promotion wakes the network.
                    if (adjacent != connection && !caa$watch(blockFace.getPos().relative(adjacent.side)))
                        continue;
                    PipeConnection.Flow existing = ((PipeConnectionAccessor) adjacent).getFlow().orElse(null);
                    if (existing != null && !existing.fluid.isFluidEqual(fluid)
                        && !((FlowEx) existing).caa$isOrphaned()) {
                        if (AllConfigs.SERVER.PIPE_FLOW_COLLISION.get()) {
                            FluidReactions.handlePipeFlowCollision(world, blockFace.getPos(), existing.fluid, fluid);
                            ci.cancel();
                            return false;
                        }
                        collision = true;
                        break;
                    }
                    if (adjacent != connection)
                        next.add(adjacent);
                }
                if (collision)
                    continue;

                boolean isLoaded = true;
                boolean changed = caa$ensureFlow(connection, true, blockFace.getPos());
                for (PipeConnection adjacent : next) {
                    if (!caa$state.isValid())
                        break;
                    changed |= caa$ensureFlow(adjacent, false, blockFace.getPos());

                    PipeConnectionAccessor accessor = (PipeConnectionAccessor) adjacent;
                    FlowSource adjacentSource = accessor.getSource().orElse(null);
                    if (adjacentSource == null && adjacent.determineSource(world, blockFace.getPos()))
                        adjacentSource = accessor.getSource().orElse(null);
                    if (adjacentSource == null) {
                        isLoaded = false;
                        continue;
                    }
                    if (adjacentSource instanceof FlowSource.Blocked)
                        continue;

                    BlockFace adjacentLocation = new BlockFace(blockFace.getPos(), adjacent.side);
                    if (adjacentSource.isEndpoint()) {
                        // Another branch may keep this same frontier entry pending for many ticks.
                        if (caa$targetFaces.add(adjacentLocation))
                            targets.add(Pair.of(adjacentLocation, adjacentSource.provideHandler()));
                    } else if (visited.add(adjacentLocation.getConnectedPos())) {
                        queued.add(adjacentLocation.getOpposite());
                        shouldContinue = true;
                    }
                }
                if (changed)
                    behaviour.blockEntity.sendData();
                if (!caa$state.isValid()) {
                    ci.cancel();
                    return false;
                }
                if (isLoaded)
                    iterator.remove();
            }
            if (!shouldContinue)
                break;
        }
        return false;
    }

    @Unique
    private boolean caa$ensureFlow(PipeConnection connection, boolean inbound, BlockPos pos) {
        PipeConnectionAccessor accessor = (PipeConnectionAccessor) connection;
        PipeConnection.Flow flow = accessor.getFlow().orElse(null);
        if (flow == null || flow.inbound != inbound || !flow.fluid.isFluidEqual(fluid)) {
            if (flow != null) {
                ((FlowEx) flow).caa$invalidateOwners();
                // A pending frontier can revisit a face that this network already owns.
                if (!caa$state.isValid())
                    return false;
            }
            accessor.invokeTryStartingNewFlow(inbound, fluid);
            flow = accessor.getFlow().orElseThrow();
        }

        // Even a completed flow can gain a new owner without changing its appearance.
        ((FlowEx) flow).caa$attach(caa$state);
        if (flow.complete)
            return false;
        connection.tickFlowProgress(world, pos);
        return true;
    }

    // 重建网络时清除前方液流
    @Inject(method = "reset", at = @At("HEAD"))
    private void beforeReset(CallbackInfo ci) {
        source = LazyOptional.empty();
        cache.clear();
        // Create also calls reset() from its constructor, before any flow exists.
        if (!targets.isEmpty())
            caa$targetFaces.clear();
        NetworkState old = caa$state;
        caa$state = null;
        if (old != null) {
            boolean unloaded = caa$blockEntity == null || caa$blockEntity.isChunkUnloaded();
            if (world instanceof ServerLevel server)
                FluidChunkManager.get(server).unwatch(old, unloaded);
            old.invalidate();
            if (!unloaded)
                PipelineHelper.releaseFlows(world, visited, old);
        }
        caa$blockEntity = null;
    }
}
