package net.apertyotis.createandesiteabound.mixin.create.jei;

import com.simibubi.create.compat.jei.category.SpoutCategory;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import mezz.jei.api.runtime.IIngredientManager;
import net.apertyotis.createandesiteabound.AllConfigs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(value = SpoutCategory.class, remap = false)
public abstract class SpoutCategoryMixin {
    @Inject(method = "consumeRecipes", at = @At("HEAD"), cancellable = true)
    private static void showAutoDraining(Consumer<EmptyingRecipe> consumer, IIngredientManager ingredientManager, CallbackInfo ci) {
        if (!AllConfigs.CLIENT.JEI_FILLING_EMPTYING_RECIPE_GEN.get())
            ci.cancel();
    }
}
