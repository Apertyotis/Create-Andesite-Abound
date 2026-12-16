package net.apertyotis.createandesiteabound.compat.jei;

import com.simibubi.create.compat.jei.category.BasinCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedBlazeBurner;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import net.minecraft.client.gui.GuiGraphics;

import javax.annotation.ParametersAreNonnullByDefault;

public class PotCookingCategory extends BasinCategory {

    private static final PotCookingElement pot = new PotCookingElement();
    private static final AnimatedBlazeBurner heater = new AnimatedBlazeBurner();

    public PotCookingCategory(Info<BasinRecipe> info) {
        super(info, true);
    }

    @Override
    @ParametersAreNonnullByDefault
    public void draw(BasinRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        super.draw(recipe, recipeSlotsView, graphics, mouseX, mouseY);

        HeatCondition heatCondition = recipe.getRequiredHeat();
        if (heatCondition != HeatCondition.NONE) {
            heater.withHeat(heatCondition.visualizeAsBlazeBurner()).draw(graphics, getBackground().getWidth() / 2 + 3, 55);
        }

        pot.draw(graphics, getBackground().getWidth() / 2 + 3, 34);
    }
}
