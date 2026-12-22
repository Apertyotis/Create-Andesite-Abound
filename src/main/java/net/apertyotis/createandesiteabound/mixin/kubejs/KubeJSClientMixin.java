package net.apertyotis.createandesiteabound.mixin.kubejs;

import dev.latvian.mods.kubejs.client.KubeJSClient;
import net.apertyotis.createandesiteabound.content.ponder.PonderVisibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KubeJSClient.class, remap = false)
public abstract class KubeJSClientMixin {
    @Inject(method = "reloadClientScripts", at = @At("TAIL"))
    private static void onReload(CallbackInfo ci) {
        PonderVisibility.reload();
    }
}
