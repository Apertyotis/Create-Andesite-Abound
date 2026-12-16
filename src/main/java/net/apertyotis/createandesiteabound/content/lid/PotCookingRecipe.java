package net.apertyotis.createandesiteabound.content.lid;

import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeBuilder.ProcessingRecipeParams;
import net.apertyotis.createandesiteabound.AllRecipeTypes;

public class PotCookingRecipe extends BasinRecipe {
    public PotCookingRecipe(ProcessingRecipeParams params) {
        super(AllRecipeTypes.MELTING.type(), params);
    }
}
