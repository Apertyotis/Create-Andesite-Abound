package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.*;
import com.simibubi.create.foundation.utility.BlockFace;
import com.simibubi.create.foundation.utility.animation.LerpedFloat;
import net.apertyotis.createandesiteabound.content.fluids.FluidChunkManager;
import net.apertyotis.createandesiteabound.content.fluids.FlowEx;
import net.apertyotis.createandesiteabound.content.fluids.FluidNetworkEx;
import net.apertyotis.createandesiteabound.content.fluids.FluidTransportBehaviourEx;
import net.apertyotis.createandesiteabound.content.fluids.PipelineHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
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

import java.util.Optional;
import java.util.function.Predicate;

@Mixin(value = PipeConnection.class, remap = false)
public abstract class PipeConnectionMixin {
    @Shadow
    Optional<PipeConnection.Flow> flow;

    @Shadow
    Optional<FlowSource> source;

    @Shadow
    Optional<FlowSource> previousSource;

    @Shadow
    public abstract boolean determineSource(Level world, BlockPos pos);

    @Shadow
    Optional<FluidNetwork> network;

    @Shadow
    protected abstract boolean tryStartingNewFlow(boolean inbound, FluidStack providedFluid);

    @Inject(method = "flipFlowsIfPressureReversed", at = @At(value = "FIELD",
        target = "Lcom/simibubi/create/content/fluids/PipeConnection$Flow;inbound:Z", opcode = Opcodes.PUTFIELD))
    private void invalidateReversedFlow(CallbackInfoReturnable<Boolean> cir) {
        PipeConnection.Flow previous = flow.orElseThrow();
        ((FlowEx) previous).caa$invalidateOwners();
        // An input becoming an output will no longer drive its network on the next tick.
        if (previous.inbound)
            network.ifPresent(FluidNetwork::reset);
    }

    // Pumps and networks rebuild both values. Clients still need them for rendering.
    @ModifyExpressionValue(method = "serializeNBT", at = {
        @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/PipeConnection;hasPressure()Z"),
        @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/PipeConnection;hasFlow()Z")
    }, require = 2, expect = 2)
    private boolean syncRuntimeStateOnly(boolean present, CompoundTag tag, boolean clientPacket) {
        return clientPacket && present;
    }

    @Inject(method = "serializeNBT", at = @At("TAIL"))
    private void savePendingOpenEnd(CompoundTag tag, boolean clientPacket, CallbackInfo ci) {
        // wipePressure parks the real tank in previousSource until the neighbour is active.
        if (!clientPacket && source.isEmpty() && previousSource.orElse(null) instanceof OpenEndedPipe pending) {
            Direction side = ((PipeConnection)(Object) this).side;
            tag.getCompound(side.getName()).put("OpenEnd", pending.serializeNBT());
        }
    }

    // Use Create's missing-field paths for legacy saves without mutating the input tag.
    @WrapOperation(
        method = "deserializeNBT",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/CompoundTag;contains(Ljava/lang/String;)Z", remap = true)
    )
    private boolean ignoreSavedRuntimeState(
        CompoundTag data, String key, Operation<Boolean> original, @Local(argsOnly = true) boolean clientPacket
    ) {
        if (!clientPacket && (key.equals("Pressure") || key.equals("Flow")))
            return false;
        return original.call(data, key);
    }

    @Inject(method = "deserializeNBT", at = @At("HEAD"))
    private void releaseBeforeRead(CompoundTag tag, BlockPos pos, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket)
            return;
        if (flow.isPresent()) {
            ((FlowEx) flow.get()).caa$invalidateOwners();
            flow = Optional.empty();
        }
        network.ifPresent(FluidNetwork::reset);
        network = Optional.empty();
    }

    @Inject(method = "deserializeNBT", at = @At("TAIL"))
    private void deferOpenEndResolution(CompoundTag tag, BlockPos pos, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket)
            return;
        // determineSource will reuse this tank only if the face is still an open end.
        previousSource = source;
        source = Optional.empty();
    }

    @Unique
    private boolean caa$neighbourActive(Level world, BlockPos pos) {
        Direction side = ((PipeConnection)(Object) this).side;
        int x = pos.getX() + side.getStepX();
        int z = pos.getZ() + side.getStepZ();
        // Avoid allocating a neighbour position for every face on every tick.
        return ChunkPos.asLong(pos) == ChunkPos.asLong(x >> 4, z >> 4)
            || FluidChunkManager.isActive(world, pos.relative(side));
    }

    @WrapMethod(method = "determineSource")
    private boolean resolveActiveSource(Level world, BlockPos pos, Operation<Boolean> original) {
        if (!caa$neighbourActive(world, pos))
            return false;
        boolean hadOpenEnd = PipelineHelper.hasStoredOpenEnd((PipeConnection) (Object) this);
        if (!original.call(world, pos))
            return false;

        // A confirmed replacement drops the saved tank. Do not revive it on a later retry.
        if (hadOpenEnd && !(source.orElse(null) instanceof OpenEndedPipe)) {
            previousSource = Optional.empty();
            PipelineHelper.markPipeUnsaved(world, pos);
        }
        if (source.isPresent() && source.get().isEndpoint()
            && FluidPropagator.getPipe(world, pos) instanceof FluidTransportBehaviourEx ex)
            ex.caa$sourceChanged();
        return true;
    }

    @Inject(method = "manageSource", at = @At("HEAD"), cancellable = true)
    private void validateSource(Level world, BlockPos pos, CallbackInfo ci) {
        if (!caa$neighbourActive(world, pos)) {
            ci.cancel();
            return;
        }
        if (source.isEmpty() || world.getGameTime() % 20 != 0)
            return;
        FlowSource current = source.get();
        if (current instanceof FlowSource.OtherPipe)
            return;
        Direction side = ((PipeConnection)(Object) this).side;
        BlockPos relative = pos.relative(side);
        if (world.getChunk(relative.getX() >> 4, relative.getZ() >> 4, ChunkStatus.FULL, false) == null)
            return;
        if (current instanceof OpenEndedPipe) {
            if (FluidPropagator.isOpenEnd(world, pos, side))
                return;
            previousSource = source;
        } else if (current instanceof FlowSource.FluidHandler) {
            if (FluidPropagator.hasFluidCapability(world, relative, side.getOpposite())
                && current.provideHandler().isPresent())
                return;
        } else if (!(current instanceof FlowSource.Blocked)) {
            return;
        }

        // Retry blocked faces too. Rebuild pressure only if the kind of connection changed.
        if (!determineSource(world, pos))
            return;
        if (current.isEndpoint())
            network.ifPresent(FluidNetwork::reset);
        if (current.getClass() != source.get().getClass()
            && FluidPropagator.getPipe(world, pos) instanceof FluidTransportBehaviourEx ex)
            ex.caa$scheduleUpdate();
    }

    @Inject(method = "manageFlows", at = @At("HEAD"), cancellable = true)
    private void betterManageFlows(
        Level world, BlockPos pos, FluidStack ignored,
        Predicate<FluidStack> filter, CallbackInfoReturnable<Boolean> cir
    ) {
        PipeConnection connection = (PipeConnection)(Object) this;

        // Check before even simulating a drain against a cached source.
        if (!caa$neighbourActive(world, pos) || (source.isEmpty() && !determineSource(world, pos))) {
            network.ifPresent(FluidNetwork::reset);
            network = Optional.empty();
            cir.setReturnValue(false);
            return;
        }

        // 源液体流变化不再抛弃原流体网络，需要流体网络批量处理液流
        boolean changed = false;
        FluidStack oldFluid = FluidStack.EMPTY;
        FlowSource flowSource = source.get();
        if (flow.isEmpty() || !flow.get().inbound || ((FlowEx) flow.get()).caa$isOrphaned()) {
            if (flow.isPresent())
                ((FlowEx) flow.get()).caa$invalidateOwners();
            changed = flow.isPresent();
            flow = Optional.empty();
            changed |= tryStartingNewFlow(true, flowSource.provideFluid(filter));
        } else {
            PipeConnection.Flow flow = this.flow.get();
            IFluidHandler handler = flowSource.provideHandler().resolve().orElse(null);
            FluidStack extracted = handler == null ? FluidStack.EMPTY :
                handler.drain(flow.fluid, IFluidHandler.FluidAction.SIMULATE);
            if (extracted.isEmpty() || !flow.fluid.isFluidEqual(extracted) || !filter.test(extracted)) {
                oldFluid = flow.fluid;
                this.flow = Optional.empty();
                changed = true;
            }
        }

        if (network.isEmpty()) {
            // 不再传入 flowSource::provideHandler，flowSource 可能来自已失效的旧 source
            network = Optional.of(new FluidNetwork(world, new BlockFace(pos, connection.side), () -> {
                if (source.isPresent()) {
                    return source.get().provideHandler();
                } else {
                    return LazyOptional.empty();
                }
            }));
            if (network.get() instanceof FluidNetworkEx ex)
                ex.caa$setOldFluid(oldFluid);
        }
        network.get().tick();

        cir.setReturnValue(changed);
    }

    // 动画速度覆盖
    @WrapOperation(
        method = "tickFlowProgress",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/utility/animation/LerpedFloat;setValue(D)V"
        )
    )
    private void immediateFlow(LerpedFloat instance, double value, Operation<Void> original) {
        original.call(instance, 1d);
    }
}
