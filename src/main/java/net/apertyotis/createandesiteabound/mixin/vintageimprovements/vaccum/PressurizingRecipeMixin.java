package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vaccum;

import com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.PressurizingRecipe;
import com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.apertyotis.createandesiteabound.foundation.FilterItemHelper;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PressurizingRecipe.class, remap = false)
public abstract class PressurizingRecipeMixin {

    @Shadow
    private static boolean apply(BasinBlockEntity basin, Recipe<?> recipe, VacuumChamberBlockEntity be, boolean test, int step) {
        return false;
    }

    @Inject(method = "match", at = @At("HEAD"), cancellable = true)
    private static void redirectFilterTest(
        BasinBlockEntity basin, Recipe<?> recipe,
        VacuumChamberBlockEntity be, int step, CallbackInfoReturnable<Boolean> cir
    ) {
        if (recipe instanceof ProcessingRecipe<?> processingRecipe) {
            if (FilterItemHelper.testWithBasin(basin, processingRecipe))
                cir.setReturnValue(apply(basin, recipe, be, true, step));
            else
                cir.setReturnValue(false);
        }
    }
}
