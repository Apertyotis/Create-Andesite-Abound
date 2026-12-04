package net.apertyotis.createandesiteabound.mixin.create.kinetics.crusher;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CrushingWheelControllerBlock.class, remap = false)
public abstract class CrushingWheelControllerBlockMixin {
    @WrapOperation(
        method = "lambda$updateSpeed$1",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/crusher/CrushingWheelBlockEntity;getSpeed()F",
            ordinal = 0
        )
    )
    private static float setPlacedBy(
        CrushingWheelBlockEntity instance, Operation<Float> original,
        @Local(argsOnly = true) CrushingWheelControllerBlockEntity be
    ) {
        float result = original.call(instance);
        OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
        if (behaviour != null) {
            OwnerBehaviour otherBehaviour = instance.getBehaviour(OwnerBehaviour.TYPE);
            behaviour.setOwner(otherBehaviour == null ? null : otherBehaviour.getOwner());
        }
        return result;
    }
}
