package net.apertyotis.createandesiteabound.mixin.create.ponder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.infrastructure.command.SConfigureConfigPacket;
import net.apertyotis.createandesiteabound.content.ponder.PonderVisibility;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(value = SConfigureConfigPacket.Actions.class, remap = false)
public abstract class OpenPonderActionMixin {
    @WrapOperation(
        method = "openPonder",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Map;containsKey(Ljava/lang/Object;)Z"
        )
    )
    private static boolean visibleScenes(Map<?, ?> instance, Object object, Operation<Boolean> original) {
        return original.call(instance, object) && PonderVisibility.hasScenes((ResourceLocation) object);
    }
}
