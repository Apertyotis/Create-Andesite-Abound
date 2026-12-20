package net.apertyotis.createandesiteabound.mixin.createoreexcavation;

import com.tom.createores.jei.ExcavatingCategory;
import com.tom.createores.recipe.ExcavatingRecipe;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.apertyotis.createandesiteabound.compat.jei.ResearchWidget;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.ParametersAreNonnullByDefault;

@Mixin(value = ExcavatingCategory.class, remap = false)
public abstract class ExcavatingCategoryMixin implements IRecipeCategory<ExcavatingRecipe> {
    @Override
    @ParametersAreNonnullByDefault
    public void createRecipeExtras(IRecipeExtrasBuilder builder, ExcavatingRecipe recipe, IFocusGroup focuses) {
        ScreenPosition pos = ResearchWidget.TARGET.get(getClass());
        if (pos == null)
            return;
        ResourceLocation id = TechTreeManager.belongsToWhichResearch(Minecraft.getInstance().level, recipe.getId());
        if (id == null)
            return;
        ResearchWidget widget = new ResearchWidget(pos, id);
        builder.addWidget(widget);
        builder.addInputHandler(widget);
    }
}
