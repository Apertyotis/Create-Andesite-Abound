package net.apertyotis.createandesiteabound.mixin.vintageimprovements.curving_press;

import com.negodya1.vintageimprovements.compat.jei.category.CurvingCategory;
import com.negodya1.vintageimprovements.content.kinetics.curving_press.CurvingRecipe;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@Mixin(value = CurvingCategory.class, remap = false)
public abstract class CurvingCategoryMixin extends CreateRecipeCategory<CurvingRecipe> {

    public CurvingCategoryMixin(Info<CurvingRecipe> info) {
        super(info);
    }

    @SuppressWarnings("removal")
    @ParametersAreNonnullByDefault
    @Override
    public @NotNull List<Component> getTooltipStrings(CurvingRecipe recipe, IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        List<Component> tooltip = new ArrayList<>();
        if (mouseX > 70 && mouseX < 103 && mouseY > -1 && mouseY < 48) {
            tooltip.add(Component.translatable("jei.text.processing_duration", 10));
        }
        return tooltip;
    }
}
