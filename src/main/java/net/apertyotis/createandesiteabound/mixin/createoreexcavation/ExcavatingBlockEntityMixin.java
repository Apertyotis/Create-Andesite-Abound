package net.apertyotis.createandesiteabound.mixin.createoreexcavation;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.tom.createores.block.entity.ExcavatingBlockEntity;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = ExcavatingBlockEntity.class, remap = false)
public abstract class ExcavatingBlockEntityMixin {
    @Shadow
    protected int progress;

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/base/IRotate$SpeedLevel;getSpeedValue()F",
            ordinal = 0
        )
    )
    private float fixedSpeedValue1(IRotate.SpeedLevel instance, Operation<Float> original) {
        return 256;
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "FIELD",
            target = "Lcom/tom/createores/block/entity/ExcavatingBlockEntity;progress:I",
            opcode = Opcodes.PUTFIELD,
            ordinal = 0
        )
    )
    private void fixedProgress(ExcavatingBlockEntity<?> instance, int value, Operation<Void> original) {
        original.call(instance, progress + 1);
    }

    @WrapOperation(
        method = "write",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/base/IRotate$SpeedLevel;getSpeedValue()F"
        )
    )
    private float fixedSpeedValue2(IRotate.SpeedLevel instance, Operation<Float> original) {
        return 256;
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour((SmartBlockEntity)(Object) this));
    }

    @WrapMethod(method = "updateRecipe")
    private void matchesTechnology(Operation<Void> original) {
        CallerContext.withContext(this, original::call);
    }
}
