package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vaccum;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.negodya1.vintageimprovements.compat.jei.category.PressurizingCategory;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import net.apertyotis.createandesiteabound.content.burner.LiquidBurningSuperHeat;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = PressurizingCategory.class, remap = false)
public abstract class PressurizingCategoryMixin {
    @ModifyVariable(method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V", at = @At("STORE"), name = "xOffset")
    private int modifyLayout1(int value, @Local(name = "size") int size) {
        return value - (size >= 4 ? 8 : 0);
    }

    @Expression("? % 3")
    @ModifyExpressionValue(method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int modifyLayout2(int original, @Local(name = "i") int i) {
        return i % 4;
    }

    @Expression("? / 3")
    @ModifyExpressionValue(method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int modifyLayout3(int original, @Local(name = "i") int i) {
        return i / 4;
    }

    @WrapOperation(
        method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
        at = @At(
            value = "INVOKE",
            target = "Lmezz/jei/api/gui/builder/IRecipeSlotBuilder;addItemStack(Lnet/minecraft/world/item/ItemStack;)Lmezz/jei/api/gui/builder/IIngredientAcceptor;",
            ordinal = 2
        )
    )
    private IIngredientAcceptor<IRecipeSlotBuilder> redirectSuperHeatCatalyst(
        IRecipeSlotBuilder builder, ItemStack stack,
        Operation<IIngredientAcceptor<IRecipeSlotBuilder>> original
    ) {
        return LiquidBurningSuperHeat.appendSuperHeatCatalyst(builder, stack);
    }

    @WrapOperation(
        method = "getTooltipStrings(Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)Ljava/util/List;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;",
            remap = true
        )
    )
    private MutableComponent replaceTranslateKey(String key, Object[] args, Operation<MutableComponent> original) {
        return original.call("jei.text.processing_duration", args);
    }
}
