package net.apertyotis.createandesiteabound.mixin.vintageimprovements.curving_press;

import com.negodya1.vintageimprovements.compat.jei.category.AutoCurvingCategory;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.List;

@Mixin(value = AutoCurvingCategory.class, remap = false)
public abstract class AutoCurvingCategoryMixin extends CreateRecipeCategory<CraftingRecipe> {

    public AutoCurvingCategoryMixin(Info<CraftingRecipe> info) {
        super(info);
    }

    @SuppressWarnings("removal")
    @ParametersAreNonnullByDefault
    @Override
    public @NotNull List<Component> getTooltipStrings(CraftingRecipe recipe, IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        List<Component> tooltip = new ArrayList<>();
        if (mouseX > 70 && mouseX < 103 && mouseY > -1 && mouseY < 48) {
            tooltip.add(Component.translatable("jei.text.processing_duration", 10));
        }
        return tooltip;
    }
}
