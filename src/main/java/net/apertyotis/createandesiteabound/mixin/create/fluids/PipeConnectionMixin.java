package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.*;
import com.simibubi.create.foundation.utility.BlockFace;
import com.simibubi.create.foundation.utility.animation.LerpedFloat;
import net.apertyotis.createandesiteabound.content.fluids.FluidNetworkEx;
import net.apertyotis.createandesiteabound.content.fluids.FluidTransportBehaviourEx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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

    @Inject(method = "determineSource", at = @At("RETURN"))
    private void onSourceResolved(Level world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && source.isPresent() && source.get().isEndpoint()
            && FluidPropagator.getPipe(world, pos) instanceof FluidTransportBehaviourEx ex)
            ex.caa$sourceChanged();
    }

    @Inject(method = "manageSource", at = @At("HEAD"))
    private void validateSource(Level world, BlockPos pos, CallbackInfo ci) {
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

        // 仅区块卸载时会无效化原流体网络
        if (source.isEmpty() && !determineSource(world, pos)) {
            network = Optional.empty();
            cir.setReturnValue(false);
            return;
        }

        // 源液体流变化不再抛弃原流体网络，需要流体网络批量处理液流
        boolean changed = false;
        FluidStack oldFluid = FluidStack.EMPTY;
        FlowSource flowSource = source.get();
        if (flow.isEmpty() || !flow.get().inbound) {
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
