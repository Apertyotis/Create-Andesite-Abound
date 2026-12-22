package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.OpenEndedPipe;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.apertyotis.createandesiteabound.content.fluids.hyper.PipelineHelper;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidTank;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

// 注入私有内部类
@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe$OpenEndFluidHandler", remap = false)
public abstract class OpenEndFluidHandlerMixin {
    @Unique
    private OpenEndedPipe caa$owner;

    @Unique
    private boolean caa$draining;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void bindOpenEnd(OpenEndedPipe owner, CallbackInfo ci) {
        caa$owner = owner;
    }

    @WrapMethod(method = "fill")
    private int trackFill(FluidStack resource, FluidAction action, Operation<Integer> original) {
        FluidStack before = caa$snapshot(action);
        boolean pulling = ((OpenEndedPipeAccessor) caa$owner).caa$wasPulling();
        try {
            return original.call(resource, action);
        } finally {
            caa$finishTransfer(action, before, pulling);
        }
    }

    @WrapMethod(method = "drainInner")
    private FluidStack trackDrain(int amount, @Nullable FluidStack filter, FluidAction action, Operation<FluidStack> original) {
        // FluidTank.drain(stack, action) calls the virtual drain(amount, action) again.
        if (caa$draining)
            return original.call(amount, filter, action);
        FluidStack before = caa$snapshot(action);
        boolean pulling = ((OpenEndedPipeAccessor) caa$owner).caa$wasPulling();
        caa$draining = true;
        try {
            return original.call(amount, filter, action);
        } finally {
            caa$draining = false;
            caa$finishTransfer(action, before, pulling);
        }
    }

    @Unique
    private FluidStack caa$snapshot(FluidAction action) {
        FluidStack fluid = ((IFluidTank) this).getFluid();
        // Forge can grow/shrink the same stack on EXECUTE. SIMULATE can only replace it.
        return action.simulate() || fluid.isEmpty() ? fluid : fluid.copy();
    }

    @Unique
    private void caa$finishTransfer(FluidAction action, FluidStack before, boolean pulling) {
        FluidTank tank = (FluidTank) (Object) this;
        OpenEndedPipeAccessor pipe = (OpenEndedPipeAccessor) caa$owner;
        if (action.simulate()) {
            // Create clears mismatched contents and flips wasPulling even during a probe.
            if (tank.getFluid() != before)
                tank.setFluid(before);
            if (pipe.caa$wasPulling() != pulling)
                pipe.caa$setWasPulling(pulling);
            return;
        }

        if (pipe.caa$wasPulling() != pulling || !before.isFluidStackIdentical(tank.getFluid()))
            PipelineHelper.markPipeUnsaved(caa$owner.getWorld(), caa$owner.getPos());
    }

    @WrapOperation(
        method = "fill",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/OpenEndedPipe;provideFluidToSpace(Lnet/minecraftforge/fluids/FluidStack;Z)Z",
            ordinal = 1
        )
    )
    private boolean provideUpdatedFluidToSpace(
        OpenEndedPipe instance, FluidStack fluid, boolean simulate, Operation<Boolean> original
    ) {
        FluidStack containedFluidStack = ((IFluidTank) this).getFluid();
        boolean hasBlockState = FluidHelper.hasBlockState(containedFluidStack.getFluid());
        if (((IFluidTank) this).getFluidAmount() == 1000 || !hasBlockState) {
            return original.call(instance, containedFluidStack, simulate);
        } else {
            return false;
        }
    }
}
