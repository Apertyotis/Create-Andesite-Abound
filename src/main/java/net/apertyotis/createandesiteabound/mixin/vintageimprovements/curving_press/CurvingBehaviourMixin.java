package net.apertyotis.createandesiteabound.mixin.vintageimprovements.curving_press;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.negodya1.vintageimprovements.content.kinetics.curving_press.CurvingBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;


@Mixin(value = CurvingBehaviour.class, remap = false)
public abstract class CurvingBehaviourMixin {
    @Definition(id = "runningTicks", field = "Lcom/negodya1/vintageimprovements/content/kinetics/curving_press/CurvingBehaviour;runningTicks:I")
    @Expression("?.runningTicks + ?")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int modifyProcessingSpeed(int original, @Cancellable CallbackInfo ci) {
        CurvingBehaviour self = (CurvingBehaviour)(Object) this;
        if (!self.getWorld().isClientSide && self.prevRunningTicks >= 120 && original > 240) {
            self.finished = true;
            self.running = false;
            self.particleItems.clear();
            self.blockEntity.sendData();
            ci.cancel();
        }
        return original;
    }
}
