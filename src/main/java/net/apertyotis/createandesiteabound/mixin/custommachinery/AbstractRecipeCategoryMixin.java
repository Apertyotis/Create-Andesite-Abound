package net.apertyotis.createandesiteabound.mixin.custommachinery;

import fr.frinn.custommachinery.api.crafting.IMachineRecipe;
import fr.frinn.custommachinery.api.guielement.IGuiElement;
import fr.frinn.custommachinery.client.integration.jei.AbstractRecipeCategory;
import fr.frinn.custommachinery.common.machine.CustomMachine;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.apertyotis.createandesiteabound.compat.custommachinery.ResearchMarkPosGuiElement;
import net.apertyotis.createandesiteabound.compat.jei.ResearchWidget;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import javax.annotation.ParametersAreNonnullByDefault;

@Mixin(value = AbstractRecipeCategory.class, remap = false)
public abstract class AbstractRecipeCategoryMixin<T extends IMachineRecipe> implements IRecipeCategory<T> {
    @Shadow
    @Final
    protected CustomMachine machine;

    @Override
    @ParametersAreNonnullByDefault
    public void createRecipeExtras(IRecipeExtrasBuilder builder, T recipe, IFocusGroup focuses) {
        ResourceLocation id = TechTreeManager.belongsToWhichResearch(Minecraft.getInstance().level, recipe.getRecipeId());
        if (id == null)
            return;
        int x = 0;
        int y = 0;
        for (IGuiElement e: machine.getJeiElements().isEmpty() ? machine.getGuiElements() : machine.getJeiElements()) {
            if (e instanceof ResearchMarkPosGuiElement) {
                x = e.getX();
                y = e.getY();
                break;
            }
        }
        ResearchWidget widget = new ResearchWidget(new ScreenPosition(x, y), id);
        builder.addWidget(widget);
        builder.addInputHandler(widget);
    }
}
