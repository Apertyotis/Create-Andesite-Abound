package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vaccum;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.negodya1.vintageimprovements.compat.jei.category.assemblies.AssemblyPressurizing;
import com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.PressurizingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AssemblyPressurizing.class, remap = false)
public abstract class AssemblyPressurizingMixin {
    @SuppressWarnings("removal")
    @WrapOperation(
        method = "setRecipe",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/compat/jei/category/CreateRecipeCategory;addFluidTooltip(I)Lmezz/jei/api/gui/ingredient/IRecipeSlotTooltipCallback;"
        )
    )
    private mezz.jei.api.gui.ingredient.IRecipeSlotTooltipCallback addPositionTooltip(
        int mbAmount, Operation<mezz.jei.api.gui.ingredient.IRecipeSlotTooltipCallback> original,
        @Local(argsOnly = true) SequencedRecipe<?> recipe
    ) {
        mezz.jei.api.gui.ingredient.IRecipeSlotTooltipCallback callback = original.call(mbAmount);
        int secondary = -1;
        if (recipe.getRecipe() instanceof PressurizingRecipe pressurizing) {
            secondary = pressurizing.getSecondaryFluidInputs();
        }
        String key = secondary == -1 ?
            "jei.text.vaccum_chamber.sequenced_primary" : "jei.text.vaccum_chamber.sequenced_secondary";
        return (view, tooltip) -> {
            callback.onTooltip(view, tooltip);
            tooltip.add(Component.translatable(key).withStyle(ChatFormatting.LIGHT_PURPLE));
        };
    }
}
