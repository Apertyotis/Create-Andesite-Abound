package net.apertyotis.createandesiteabound.content.research.data;

import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;

public class ResearchProgress {
    int[] items;
    int[] fluids;
    ResearchRecipe cachedRecipe;
    boolean complete = false;
    int completeItems = 0;
    int completeFluids = 0;

    public static final ResearchProgress COMPLETE = new ResearchProgress();
    public static final ResearchProgress DUMMY = new ResearchProgress();
    static {
        COMPLETE.complete = true;
    }

    public static ResearchProgress deserialize(CompoundTag tag, ResearchRecipe recipe) {
        ResearchProgress progress = new ResearchProgress();
        if (tag.contains("Complete") && tag.getBoolean("Complete")) {
            progress.complete = true;
        } else {
            progress.cachedRecipe = recipe;
            int[] items = tag.getIntArray("Items");
            int[] fluids = tag.getIntArray("Fluids");
            if (recipe.ingredients.size() != items.length || recipe.fluidIngredients.size() != fluids.length) {
                progress.items = new int[recipe.ingredients.size()];
                progress.fluids = new int[recipe.fluidIngredients.size()];
            } else {
                progress.items = items;
                progress.fluids = fluids;
                for (int i = 0; i < items.length; i++) {
                    progress.completeItems +=
                        items[i] >= recipe.ingredients.get(i).getSecond() ? 1 : 0;
                }
                for (int i = 0; i < fluids.length; i++) {
                    progress.completeFluids +=
                        fluids[i] >= recipe.fluidIngredients.get(i).getRequiredAmount() ? 1 : 0;
                }
            }
        }
        return progress;
    }

    public CompoundTag serialize(CompoundTag tag) {
        if (isComplete()) {
            tag.putBoolean("Complete", true);
        } else {
            tag.put("Items", new IntArrayTag(items));
            tag.put("Fluids", new IntArrayTag(fluids));
        }
        return tag;
    }

    public boolean isComplete() {
        if (complete)
            return true;
        if (cachedRecipe != null && completeItems >= cachedRecipe.ingredients.size() &&
            completeFluids >= cachedRecipe.fluidIngredients.size()
        ) {
            complete = true;
            items = null;
            fluids = null;
            cachedRecipe = null;
        }
        return complete;
    }
}
