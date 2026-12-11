package net.apertyotis.createandesiteabound.mixin.custommachinery;

import fr.frinn.custommachinery.api.crafting.ICraftingContext;
import fr.frinn.custommachinery.api.crafting.IMachineRecipe;
import fr.frinn.custommachinery.api.machine.MachineTile;
import fr.frinn.custommachinery.common.crafting.RecipeChecker;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RecipeChecker.class, remap = false)
public abstract class RecipeCheckerMixin {
    @Shadow
    @Final
    private IMachineRecipe recipe;

    @Inject(method = "check", at = @At("HEAD"), cancellable = true)
    private void matchesTechnology(MachineTile tile, ICraftingContext context, CallbackInfoReturnable<Boolean> cir) {
        if (!ResearchData.canExecuteRecipe(tile.getLevel(), tile.getOwnerId(), recipe.getRecipeId()))
            cir.setReturnValue(false);
    }
}
