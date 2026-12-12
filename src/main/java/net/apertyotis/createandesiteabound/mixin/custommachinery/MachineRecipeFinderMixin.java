package net.apertyotis.createandesiteabound.mixin.custommachinery;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.frinn.custommachinery.common.crafting.RecipeChecker;
import fr.frinn.custommachinery.common.crafting.machine.CustomMachineRecipe;
import fr.frinn.custommachinery.common.crafting.machine.MachineRecipeFinder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MachineRecipeFinder.class, remap = false)
public abstract class MachineRecipeFinderMixin {
    @WrapOperation(
        method = "findRecipe",
        at = @At(
            value = "INVOKE",
            target = "Lfr/frinn/custommachinery/common/crafting/RecipeChecker;isInventoryRequirementsOk()Z"
        )
    )
    private boolean dontRemove(RecipeChecker<CustomMachineRecipe> instance, Operation<Boolean> original) {
        boolean result = original.call(instance);
        if (!result)
            return ((RecipeCheckerAccessor) instance).getInventoryChanged();
        return true;
    }
}
