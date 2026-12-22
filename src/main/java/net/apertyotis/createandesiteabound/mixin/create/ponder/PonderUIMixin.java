package net.apertyotis.createandesiteabound.mixin.create.ponder;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.ponder.ui.PonderUI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PonderUI.class, remap = false)
public abstract class PonderUIMixin {
    @ModifyExpressionValue(
        method = "replay",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/ponder/ui/PonderUI;hasShiftDown()Z",
            remap = true
        )
    )
    private boolean dontRecompile(boolean original) {
        return false;
    }
}
