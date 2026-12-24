package net.apertyotis.createandesiteabound.content.research.client;

import com.mojang.datafixers.util.Either;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.apertyotis.createandesiteabound.compat.jei.CAAJEI;
import net.apertyotis.createandesiteabound.content.burner.LiquidBurningRecipe;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchProgress;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.apertyotis.createandesiteabound.content.transform.TransformingRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class Util {

    public enum State {
        RESEARCHED,
        IN_PROGRESS,
        AVAILABLE,
        LOCKED
    }

    public static MutableComponent getTitle(ResourceLocation id) {
        String key = id.getNamespace() + ".research." + id.getPath() + ".title";
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(id.getPath());
    }

    public static MutableComponent getDesc(ResourceLocation id) {
        String key = id.getNamespace() + ".research." + id.getPath() + ".desc";
        return I18n.exists(key) ? Component.translatable(key) : null;
    }

    private static @Nullable UUID localPlayerId() {
        Player player = Minecraft.getInstance().player;
        return player == null ? null : player.getUUID();
    }

    public static @Nullable ResearchProgress getProgress(Level level, ResourceLocation id) {
        UUID uuid = localPlayerId();
        if (uuid == null || level == null || id == null)
            return null;
        PlayerResearchData data = ResearchData.getPlayerData(level, uuid);
        return data == null ? null : data.getResearches().get(id);
    }

    public static State getState(Level level, TechTreeManager.Node node) {
        if (level == null || node == null || node.recipe == null || node.recipe.id == null)
            return State.LOCKED;
        UUID uuid = localPlayerId();
        if (uuid == null)
            return State.LOCKED;

        ResourceLocation id = node.recipe.id;
        if (ResearchData.isResearchComplete(level, uuid, id))
            return State.RESEARCHED;

        PlayerResearchData data = ResearchData.getPlayerData(level, uuid);
        if (data != null && data.getResearchQueue().contains(id))
            return State.IN_PROGRESS;

        if (node.recipe.special)
            return State.LOCKED;

        return ResearchData.canPlayerResearch(level, uuid, id) ? State.AVAILABLE : State.LOCKED;
    }

    /**
     * @return [0, 1] when the research has progress data, -1 otherwise
     */
    public static float getProgressFraction(Level level, ResourceLocation id) {
        ResearchProgress progress = getProgress(level, id);
        if (progress == null)
            return -1.0F;
        if (progress.isComplete())
            return 1.0F;

        TechTreeManager.Node node = TechTreeManager.getTechNode(level, id);
        if (node == null || node.recipe == null)
            return -1.0F;
        ResearchRecipe recipe = node.recipe;

        long total = 0;
        long submitted = 0;
        int[] items = progress.getItems();
        int[] fluids = progress.getFluids();
        for (int i = 0; i < recipe.ingredients.size(); i++) {
            int required = recipe.ingredients.get(i).getSecond();
            if (required <= 0)
                continue;
            total += required;
            if (items != null && i < items.length)
                submitted += Math.max(0, Math.min(items[i], required));
        }
        for (int i = 0; i < recipe.fluidIngredients.size(); i++) {
            int required = recipe.fluidIngredients.get(i).getRequiredAmount();
            if (required <= 0)
                continue;
            total += required;
            if (fluids != null && i < fluids.length)
                submitted += Math.max(0, Math.min(fluids[i], required));
        }
        return total <= 0 ? 1.0F : Math.min(1.0F, (float) submitted / total);
    }

    public static List<ResourceLocation> getQueue(Level level) {
        UUID uuid = localPlayerId();
        if (uuid == null || level == null)
            return Collections.emptyList();
        PlayerResearchData data = ResearchData.getPlayerData(level, uuid);
        return data == null ? Collections.emptyList() : data.getResearchQueue();
    }

    public static boolean isQueued(Level level, ResourceLocation id) {
        return id != null && getQueue(level).contains(id);
    }

    public static int getSubmitted(Level level, ResourceLocation id, ResearchViewModel.CostEntry cost) {
        if (cost == null)
            return 0;
        ResearchProgress progress = getProgress(level, id);
        if (progress == null)
            return 0;
        if (progress.isComplete())
            return cost.total;
        int[] values = cost.isFluid ? progress.getFluids() : progress.getItems();
        if (values == null || cost.index < 0 || cost.index >= values.length)
            return 0;
        return Math.max(0, Math.min(values[cost.index], cost.total));
    }

    public static int getSubmittedTime(Level level, ResourceLocation id, int duration) {
        ResearchProgress progress = getProgress(level, id);
        if (progress == null)
            return 0;
        return progress.isComplete() ? duration : Math.max(0, Math.min(progress.getSubmittedTime(), duration));
    }

    public static Component stateLabel(State state) {
        String key = switch (state) {
            case RESEARCHED -> "caa.research.ui.state.researched";
            case IN_PROGRESS -> "caa.research.ui.state.in_progress";
            case AVAILABLE -> "caa.research.ui.state.available";
            default -> "caa.research.ui.state.locked";
        };
        return Component.translatable(key);
    }

    public static Either<ItemStack, FluidStack> findAnyInput(
        @Nullable Object recipe, @Nullable ResourceLocation jeiType) {
        if (recipe instanceof LiquidBurningRecipe burning) {
            for(FluidStack fluidStack: burning.getFluidIngredient().getMatchingFluidStacks()) {
                if (!fluidStack.isEmpty())
                    return Either.right(fluidStack);
            }
            return null;
        } else if (recipe instanceof TransformingRecipe transforming) {
            if (transforming.from != null && transforming.from != Items.AIR)
                return Either.left(new ItemStack(transforming.from));
            return null;
        } else if (recipe instanceof Recipe<?> vanillaRecipe) {
            for (Ingredient ingredient : vanillaRecipe.getIngredients()) {
                for (ItemStack itemStack: ingredient.getItems()) {
                    if (!itemStack.isEmpty())
                        return Either.left(itemStack);
                }
            }
        }
        if (recipe instanceof ProcessingRecipe<?> processing) {
            for (FluidIngredient ingredient: processing.getFluidIngredients()) {
                for (FluidStack fluidStack: ingredient.getMatchingFluidStacks()) {
                    if (!fluidStack.isEmpty())
                        return Either.right(fluidStack);
                }
            }
        }
        return findTypedIngredient(recipe, jeiType, RecipeIngredientRole.INPUT);
    }

    public static Either<ItemStack, FluidStack> findAnyOutput(
        Level level, @Nullable Object recipe, @Nullable ResourceLocation jeiType) {
        if (recipe instanceof ProcessingRecipe<?> processing) {
            List<ProcessingOutput> results = processing.getRollableResults();
            if (!results.isEmpty()) {
                for (ProcessingOutput output: results) {
                    if (!output.getStack().isEmpty())
                        return Either.left(output.getStack());
                }
            }
            NonNullList<FluidStack> fluidResults = processing.getFluidResults();
            if (!fluidResults.isEmpty()) {
                for (FluidStack fluidStack: fluidResults) {
                    if (!fluidStack.isEmpty())
                        return Either.right(fluidStack);
                }
            }
        } else if (recipe instanceof LiquidBurningRecipe) {
            return null;
        } else if (recipe instanceof Recipe<?> vanillaRecipe) {
            ItemStack itemStack = vanillaRecipe.getResultItem(level.registryAccess());
            if (!itemStack.isEmpty())
                return Either.left(itemStack);
        }
        return findTypedIngredient(recipe, jeiType, RecipeIngredientRole.OUTPUT);
    }

    public static Either<ItemStack, FluidStack> findTypedIngredient(
        @Nullable Object recipe, @Nullable ResourceLocation jeiType, RecipeIngredientRole role) {
        IRecipeSlotsView view = CAAJEI.getSlotView(recipe, jeiType);
        if (view == null)
            return null;
        for (IRecipeSlotView slot : view.getSlotViews()) {
            if (slot.getRole() != role)
                continue;
            Optional<ITypedIngredient<?>> output = slot.getAllIngredients()
                .filter(ingredient -> {
                    if (ingredient.getType() == VanillaTypes.ITEM_STACK)
                        return !((ItemStack) ingredient.getIngredient()).isEmpty();
                    else if (ingredient.getType() == ForgeTypes.FLUID_STACK)
                        return !((FluidStack) ingredient.getIngredient()).isEmpty();
                    return false;
                }).findAny();
            if (output.isPresent()) {
                if (output.get().getType() == VanillaTypes.ITEM_STACK)
                    return Either.left((ItemStack) output.get().getIngredient());
                else if (output.get().getType() == ForgeTypes.FLUID_STACK)
                    return Either.right((FluidStack) output.get().getIngredient());
            }
        }
        return null;
    }
}
