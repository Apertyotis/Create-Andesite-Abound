package net.apertyotis.createandesiteabound.mixin.create.fluids.pumps;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.simibubi.create.content.fluids.pump.PumpBlockEntity$PumpFluidTransferBehaviour", remap = false)
public abstract class PumpFluidTransferBehaviourMixin {
    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Ljava/lang/Math;abs(F)F"
        )
    )
    private float limitPressure(float a, Operation<Float> original) {
        return Math.min(original.call(a), 250f);
    }
}
