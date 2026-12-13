package net.apertyotis.createandesiteabound.mixin.minecraft.level;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.apertyotis.createandesiteabound.content.spawnsettings.SpawnSettingsData;
import net.minecraft.server.level.ServerChunkCache;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerChunkCache.class)
public abstract class ServerChunkCacheMixin {
    @WrapOperation(
        method = "tickChunks",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/server/level/ServerChunkCache;spawnEnemies:Z",
            opcode = Opcodes.GETFIELD
        )
    )
    private boolean spawnSettings1(ServerChunkCache cache, Operation<Boolean> original) {
        return original.call(cache) && SpawnSettingsData.canMobSpawn(cache.level, true);
    }

    @WrapOperation(
        method = "tickChunks",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/server/level/ServerChunkCache;spawnFriendlies:Z",
            opcode = Opcodes.GETFIELD
        )
    )
    private boolean spawnSettings2(ServerChunkCache cache, Operation<Boolean> original) {
        return original.call(cache) && SpawnSettingsData.canMobSpawn(cache.level, false);
    }
}
