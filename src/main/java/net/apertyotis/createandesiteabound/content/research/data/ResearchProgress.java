package net.apertyotis.createandesiteabound.content.research.data;

import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.Pair;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;

public class ResearchProgress {
    private int[] items;
    private int[] fluids;
    private ResearchRecipe cachedRecipe;
    private boolean complete = false;
    private int completeItemEntries = 0;
    private int completeFluidEntries = 0;
    private int submittedItems = 0;
    private int submittedFluids = 0;
    private int submittedTime = 0;

    public static final ResearchProgress DUMMY = new ResearchProgress();
    public static final ResearchProgress COMPLETE = new ResearchProgress();
    static {
        COMPLETE.complete = true;
    }

    ResearchProgress() {}

    public static ResearchProgress create(ResearchRecipe recipe) {
        ResearchProgress progress = new ResearchProgress();
        progress.cachedRecipe = recipe;
        progress.items = new int[recipe.ingredients.size()];
        progress.fluids = new int[recipe.fluidIngredients.size()];
        return progress;
    }

    public int test(ItemStack itemStack, int preferred) {
        if (isComplete() || cachedRecipe == null || itemStack.isEmpty())
            return -1;
        int size = cachedRecipe.ingredients.size();
        if (preferred >= 0 && preferred < size) {
            Pair<Ingredient, Integer> pair = cachedRecipe.ingredients.get(preferred);
            if (items[preferred] < pair.getSecond() && pair.getFirst().test(itemStack))
                return preferred;
        }
        for (int i = 0; i < size; i++) {
            if (i == preferred)
                continue;
            Pair<Ingredient, Integer> pair = cachedRecipe.ingredients.get(i);
            if (items[i] < pair.getSecond() && pair.getFirst().test(itemStack))
                return i;
        }
        return -1;
    }

    public int test(FluidStack fluidStack, int preferred) {
        if (isComplete() || cachedRecipe == null || fluidStack.isEmpty())
            return -1;
        int size1 = cachedRecipe.ingredients.size();
        int size2 = cachedRecipe.fluidIngredients.size();
        if (preferred >= size1 && preferred < size1 + size2) {
            FluidIngredient ingredient = cachedRecipe.fluidIngredients.get(preferred - size1);
            if (fluids[preferred - size1] < ingredient.getRequiredAmount() && ingredient.test(fluidStack))
                return preferred;
        }
        for (int i = 0; i < size2; i++) {
            if (i + size1 == preferred)
                continue;
            FluidIngredient ingredient = cachedRecipe.fluidIngredients.get(i);
            if (fluids[i] < ingredient.getRequiredAmount() && ingredient.test(fluidStack))
                return i + size1;
        }
        return -1;
    }

    public int calcTargetAmount(int elapsedTime, int index) {
        if (isComplete() || cachedRecipe == null || elapsedTime <= 0)
            return -1;
        int size1 = cachedRecipe.ingredients.size();
        int size2 = cachedRecipe.fluidIngredients.size();
        if (index >= 0 && index < size1) {
            Pair<Ingredient, Integer> pair = cachedRecipe.ingredients.get(index);
            int target = calcTargetAmount(elapsedTime, true);
            target = Math.min(pair.getSecond() - items[index], target);
            return Math.max(target, 0);
        } else if (index >= size1 && index < size1 + size2) {
            index -= size1;
            FluidIngredient ingredient = cachedRecipe.fluidIngredients.get(index);
            int target = calcTargetAmount(elapsedTime, false);
            target = Math.min(ingredient.getRequiredAmount() - fluids[index], target);
            return Math.max(target, 0);
        } else {
            return -1;
        }
    }

    public int calcTargetAmount(int elapsedTime, boolean forItems) {
        long N = cachedRecipe.totalItems * 250L + cachedRecipe.totalFluids;
        long n = submittedItems * 250L + submittedFluids;
        long target;
        if (cachedRecipe.duration > 0)
            target = N * (submittedTime + elapsedTime) / cachedRecipe.duration - n;
        else
            target = N - n;
        if (forItems)
            target = target / 250;
        return (int) target;
    }

    public void submit(Level level, int index, int amount, int time) {
        if (isComplete() || cachedRecipe == null || amount < 0)
            return;
        int size1 = cachedRecipe.ingredients.size();
        int size2 = cachedRecipe.fluidIngredients.size();
        if (index >= 0 && index < size1) {
            int max = cachedRecipe.ingredients.get(index).getSecond();
            items[index] = Math.min(items[index] + amount, max);
            submittedTime = Math.min(submittedTime + time, cachedRecipe.duration);
            submittedItems = Math.min(submittedItems + amount, cachedRecipe.totalItems);
            if (items[index] >= max)
                completeItemEntries++;
            updateComplete();
            setDirty(level);
        } else if (index >= size1 && index < size1 + size2) {
            index -= size1;
            int max = cachedRecipe.fluidIngredients.get(index).getRequiredAmount();
            fluids[index] = Math.min(fluids[index] + amount, max);
            submittedTime = Math.min(submittedTime + time, cachedRecipe.duration);
            submittedFluids = Math.min(submittedFluids + amount, cachedRecipe.totalFluids);
            if (fluids[index] >= max)
                completeFluidEntries++;
            updateComplete();
            setDirty(level);
        }
    }

    public int[] getItems() {
        return items;
    }

    public int[] getFluids() {
        return fluids;
    }

    public ResearchRecipe getRecipe() {
        return cachedRecipe;
    }

    public int getSubmittedTime() {
        return submittedTime;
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
                    int max = recipe.ingredients.get(i).getSecond();
                    items[i] = Math.max(Math.min(items[i], max), 0);
                    progress.submittedItems += items[i];
                    progress.completeItemEntries += items[i] >= max ? 1 : 0;
                }
                for (int i = 0; i < fluids.length; i++) {
                    int max = recipe.fluidIngredients.get(i).getRequiredAmount();
                    fluids[i] = Math.max(Math.min(fluids[i], max), 0);
                    progress.submittedFluids += fluids[i];
                    progress.completeFluidEntries += fluids[i] >= max ? 1 : 0;
                }
                progress.submittedTime = Math.max(Math.min(tag.getInt("Time"), recipe.duration), 0);
                progress.updateComplete();
            }
        }
        return progress;
    }

    public static ResearchProgress deserialize(FriendlyByteBuf buf) {
        ResearchProgress progress = new ResearchProgress();
        progress.complete = buf.readBoolean();
        if (!progress.complete) {
            int size = buf.readVarInt();
            progress.items = new int[size];
            for (int i = 0; i < size; i++)
                progress.items[i] = buf.readVarInt();
            size = buf.readVarInt();
            progress.fluids = new int[size];
            for (int i = 0; i < size; i++)
                progress.fluids[i] = buf.readVarInt();
            progress.submittedTime = buf.readVarInt();
        }
        return progress;
    }

    public CompoundTag serialize(CompoundTag tag) {
        if (isComplete()) {
            tag.putBoolean("Complete", true);
        } else {
            tag.put("Items", new IntArrayTag(items));
            tag.put("Fluids", new IntArrayTag(fluids));
            tag.putInt("Time", submittedTime);
        }
        return tag;
    }

    public void serialize(FriendlyByteBuf buf) {
        boolean complete = isComplete();
        buf.writeBoolean(complete);
        if (!complete) {
            buf.writeVarInt(items.length);
            for (int i: items)
                buf.writeVarInt(i);
            buf.writeVarInt(fluids.length);
            for (int i: fluids)
                buf.writeVarInt(i);
            buf.writeVarInt(submittedTime);
        }
    }

    public void setDirty(Level level) {
        ResearchData data = ResearchData.get(level);
        if (data != null)
            data.setDirty();
    }

    public void updateComplete() {
        if (complete)
            return;
        if (cachedRecipe != null && completeItemEntries >= cachedRecipe.ingredients.size() &&
            completeFluidEntries >= cachedRecipe.fluidIngredients.size()
        ) {
            complete = true;
            items = null;
            fluids = null;
            cachedRecipe = null;
        }
    }

    public boolean isComplete() {
        return complete;
    }
}
