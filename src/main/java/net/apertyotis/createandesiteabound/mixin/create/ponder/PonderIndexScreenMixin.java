package net.apertyotis.createandesiteabound.mixin.create.ponder;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.ponder.ui.PonderIndexScreen;
import net.apertyotis.createandesiteabound.content.ponder.PonderVisibility;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.LinkedHashSet;
import java.util.Set;

@Mixin(PonderIndexScreen.class)
public abstract class PonderIndexScreenMixin {
    @ModifyExpressionValue(method = "init", at = @At(value = "INVOKE", target = "Ljava/util/Map;keySet()Ljava/util/Set;", remap = false))
    private Set<ResourceLocation> visibleItems(Set<ResourceLocation> original) {
        Set<ResourceLocation> items = new LinkedHashSet<>(original);
        items.removeIf(id -> !PonderVisibility.hasScenes(id));
        return items;
    }
}
