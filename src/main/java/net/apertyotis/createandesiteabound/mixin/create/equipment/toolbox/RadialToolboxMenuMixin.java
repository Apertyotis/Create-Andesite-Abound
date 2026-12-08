package net.apertyotis.createandesiteabound.mixin.create.equipment.toolbox;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.equipment.toolbox.RadialToolboxMenu;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.content.toolbox.BetterToolboxHandlerClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RadialToolboxMenu.class, remap = false)
public abstract class RadialToolboxMenuMixin {
    @Expression("? / 10.0")
    @ModifyExpressionValue(method = "renderWindow", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float redirectOpenAnimationTicks(float original) {
        if (AllConfigs.CLIENT.TOOLBELT_ANIMATION_TICKS.get() <= 0)
            return 1;
        return original * 10 / AllConfigs.CLIENT.TOOLBELT_ANIMATION_TICKS.get();
    }

    // 由于窗口拦截了按键事件，需要在此处追加处理
    @Inject(
        method = "keyReleased",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/equipment/toolbox/RadialToolboxMenu;onClose()V"
        ),
        remap = true
    )
    private void onKeyReleased(int code, int scanCode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        BetterToolboxHandlerClient handler = BetterToolboxHandlerClient.BETTER_TOOLBOX_HANDLER_CLIENT;
        handler.keyPressed = false;
        handler.keyBlocked = false;
        handler.holdTicks = 0;
    }
}
