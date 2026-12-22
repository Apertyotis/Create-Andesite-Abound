package net.apertyotis.createandesiteabound.mixin.create.ponder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.ponder.PonderTooltipHandler;
import net.apertyotis.createandesiteabound.content.ponder.PonderVisibility;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(value = PonderTooltipHandler.class, remap = false)
public abstract class PonderTooltipHandlerMixin {
    @WrapOperation(method = "updateHovered", at = @At(value = "INVOKE", target = "Ljava/util/Map;containsKey(Ljava/lang/Object;)Z"))
    private static boolean hasVisibleScene(Map<?, ?> map, Object key, Operation<Boolean> original) {
        return original.call(map, key) && PonderVisibility.hasScenes((ResourceLocation) key);
    }
}
