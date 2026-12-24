package net.apertyotis.createandesiteabound.mixin.createdieselgenerators;

import com.google.common.collect.Iterators;
import com.google.gson.JsonElement;
import com.jesz.createdieselgenerators.other.FuelTypeManager;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;

@Mixin(value = FuelTypeManager.ReloadListener.class, remap = false)
public abstract class FuelTypeManagerMixin {
    @WrapOperation(
        method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Set;iterator()Ljava/util/Iterator;"
        )
    )
    private Iterator<Map.Entry<ResourceLocation, JsonElement>> skipEmpty(
        Set<Map.Entry<ResourceLocation, JsonElement>> instance,
        Operation<Iterator<Map.Entry<ResourceLocation, JsonElement>>> original
    ) {
        return Iterators.filter(original.call(instance), entry -> {
            JsonElement je = entry.getValue();
            return je.isJsonObject() && je.getAsJsonObject().size() > 0;
        });
    }
}
