package net.apertyotis.createandesiteabound.mixin.minecraft.level;

import net.apertyotis.createandesiteabound.content.fluids.hyper.FluidChunkManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
public abstract class LevelMixin {
    // After Forge has called onLoad(), before the first block entity ticker.
    @Inject(method = "tickBlockEntities", at = @At(value = "INVOKE",
        target = "Ljava/util/List;iterator()Ljava/util/Iterator;", ordinal = 0, remap = false))
    private void caa$updateFluidChunks(CallbackInfo ci) {
        if ((Object) this instanceof ServerLevel server)
            FluidChunkManager.get(server).beforeBlockEntities(server);
    }
}
