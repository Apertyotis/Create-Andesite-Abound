package net.apertyotis.createandesiteabound.mixin.vintageimprovements;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.VintageRecipesList;
import com.negodya1.vintageimprovements.content.kinetics.vibration.VibratingTableBlockEntity;
import com.simibubi.create.AllRecipeTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraftforge.common.crafting.IShapedRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = VintageRecipesList.class, remap = false)
public abstract class VintageRecipesListMixin {
    @WrapOperation(
        method = "initUnpacking",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;add(Ljava/lang/Object;)Z"
        )
    )
    private static boolean initCorrectUnpacking(List<Object> instance, Object e, Operation<Boolean> original) {
        CraftingRecipe recipe = (CraftingRecipe) e;
        if (recipe.getIngredients().size() == 1 &&
            !(recipe instanceof IShapedRecipe<?>) &&
            !AllRecipeTypes.shouldIgnoreInAutomation(recipe)
        ) {
            for (ItemStack stack: recipe.getIngredients().get(0).getItems())
                if (!stack.is(VibratingTableBlockEntity.storageTag))
                    return false;
            return original.call(instance, e);
        }
        return false;
    }
}
