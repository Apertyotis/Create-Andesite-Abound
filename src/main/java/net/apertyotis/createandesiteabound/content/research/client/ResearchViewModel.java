package net.apertyotis.createandesiteabound.content.research.client;

import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.AnimationTickHolder;
import com.simibubi.create.foundation.utility.Pair;
import net.apertyotis.createandesiteabound.compat.jei.CAAJEI;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchProgress;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;

/**
 * Client-side view model for the research UI.
 *
 * <p>Recipe-derived data (tree structure, icons, costs, unlocks) is built once when the screen
 * opens. Progress state, submitted amounts and the queue are read dynamically from the client
 * replica maintained by {@link ResearchData}.
 */
public final class ResearchViewModel {

    public enum State {
        RESEARCHED,
        IN_PROGRESS,
        AVAILABLE,
        LOCKED
    }

    private ResearchViewModel() {}

    // ---------------------------------------------------------------------------------------------
    // Dynamic data (client replica)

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
        if (data == null)
            return State.LOCKED;

        // Everything currently in the research queue counts as "in progress"; anything else is
        // not researched yet, so a partially researched tech removed from the queue can be
        // started again.
        if (data.getResearchQueue().contains(id))
            return State.IN_PROGRESS;

        if (node.recipe.special)
            return parentsComplete(data, node) ? State.AVAILABLE : State.LOCKED;

        return data.canPlayerResearch(level, id) ? State.AVAILABLE : State.LOCKED;
    }

    private static boolean parentsComplete(PlayerResearchData data, TechTreeManager.Node node) {
        for (TechTreeManager.Node parent : node.parents) {
            if (parent == null || parent.recipe == null)
                continue;
            ResearchProgress progress = data.getResearches().get(parent.recipe.id);
            if (progress == null || !progress.isComplete())
                return false;
        }
        return true;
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

        if (recipe.duration > 0)
            return Math.max(0.0F, Math.min(1.0F, progress.getSubmittedTime() / (float) recipe.duration));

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

    public static int getSubmitted(Level level, ResourceLocation id, CostEntry cost) {
        if (cost == null)
            return 0;
        ResearchProgress progress = getProgress(level, id);
        if (progress == null)
            return 0;
        if (progress.isComplete())
            return cost.amount;
        int[] values = cost.fluid ? progress.getFluids() : progress.getItems();
        int index = cost.fluid ? cost.fluidIndex : cost.recipeIndex;
        if (values == null || index < 0 || index >= values.length)
            return 0;
        return Math.max(0, Math.min(values[index], cost.amount));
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

    public static String titleKey(ResourceLocation id) {
        return id.getNamespace() + ".research." + id.getPath() + ".title";
    }

    public static String descriptionKey(ResourceLocation id) {
        return id.getNamespace() + ".research." + id.getPath() + ".desc";
    }

    public static Component localized(String key, String fallback) {
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(fallback);
    }

    // ---------------------------------------------------------------------------------------------
    // Tech tree flattening (static data, built once per screen)

    /**
     * Breadth-first flattening of the synced tech tree. Unreachable/orphan nodes are ignored.
     */
    public static List<TechEntry> collect(Level level) {
        List<TechTreeManager.Node> roots = TechTreeManager.getRootNodes(level);
        if (roots == null || roots.isEmpty())
            return Collections.emptyList();

        LinkedHashMap<ResourceLocation, TechTreeManager.Node> nodes = new LinkedHashMap<>();
        Deque<TechTreeManager.Node> pending = new ArrayDeque<>(roots);
        while (!pending.isEmpty()) {
            TechTreeManager.Node node = pending.poll();
            if (node == null || node.recipe == null || node.recipe.id == null)
                continue;
            if (nodes.putIfAbsent(node.recipe.id, node) != null)
                continue;
            for (TechTreeManager.Node child : node.children) {
                if (child != null)
                    pending.add(child);
            }
        }

        List<TechEntry> entries = new ArrayList<>(nodes.size());
        for (TechTreeManager.Node node : nodes.values())
            entries.add(new TechEntry(level, node));
        return entries;
    }

    // ---------------------------------------------------------------------------------------------
    // Rendering data

    /**
     * An icon that is either an item or a fluid. Fluids must be rendered directly: not every fluid
     * has a bucket item.
     */
    public static final class Icon {
        private final ItemStack item;
        private final FluidStack fluid;

        private Icon(ItemStack item, FluidStack fluid) {
            this.item = item;
            this.fluid = fluid;
        }

        public static Icon item(ItemStack stack) {
            return new Icon(stack.copy(), FluidStack.EMPTY);
        }

        public static Icon item(Item item) {
            return item(new ItemStack(item));
        }

        public static Icon fluid(FluidStack stack) {
            return new Icon(ItemStack.EMPTY, stack.copy());
        }

        /** Non-copying variants for already-owned display stacks. */
        static Icon itemRef(ItemStack stack) {
            return new Icon(stack, FluidStack.EMPTY);
        }

        static Icon fluidRef(FluidStack stack) {
            return new Icon(ItemStack.EMPTY, stack);
        }

        public ItemStack itemStack() {
            return item;
        }

        public FluidStack fluidStack() {
            return fluid;
        }

        public boolean isFluid() {
            return !fluid.isEmpty();
        }

        public boolean isEmpty() {
            return item.isEmpty() && fluid.isEmpty();
        }
    }

    /**
     * One research material. All matching items/fluids are kept so the UI can cycle through them
     * once per second.
     */
    public static final class CostEntry {
        public final List<ItemStack> itemStacks;
        public final List<FluidStack> fluidStacks;
        public final int amount;
        public final boolean fluid;
        public final int recipeIndex;
        public final int fluidIndex;

        private CostEntry(
            List<ItemStack> itemStacks, List<FluidStack> fluidStacks, int amount, boolean fluid, int recipeIndex, int fluidIndex
        ) {
            this.itemStacks = itemStacks;
            this.fluidStacks = fluidStacks;
            this.amount = amount;
            this.fluid = fluid;
            this.recipeIndex = recipeIndex;
            this.fluidIndex = fluidIndex;
        }

        static CostEntry items(List<ItemStack> stacks, int amount, int recipeIndex) {
            return new CostEntry(stacks, Collections.emptyList(), amount, false, recipeIndex, -1);
        }

        static CostEntry fluids(List<FluidStack> stacks, int amount, int fluidIndex) {
            return new CostEntry(Collections.emptyList(), stacks, amount, true, -1, fluidIndex);
        }

        public @Nullable Icon iconAt(float partialTicks) {
            int size = fluid ? fluidStacks.size() : itemStacks.size();
            if (size == 0)
                return null;
            int index = Math.floorMod((int) Math.floor((AnimationTickHolder.getTicks() + partialTicks) / 20.0F), size);
            return fluid ? Icon.fluidRef(fluidStacks.get(index)) : Icon.itemRef(itemStacks.get(index));
        }

        public String label(int submitted) {
            if (!fluid) {
                if (submitted > 0)
                    return submitted + "/" + amount;
                return String.valueOf(amount);
            }
            if (submitted > 0) {
                if (submitted % 1000 == 0 && amount % 1000 == 0)
                    return (submitted / 1000) + "/" + (amount / 1000) + "B";
                return submitted + "/" + amount + "mB";
            }
            return amount % 1000 == 0 ? (amount / 1000) + "B" : amount + "mB";
        }
    }

    /**
     * One recipe unlocked by research. When the recipe has no item/fluid output the processing
     * machine (from JEI catalysts) is used as the main icon and the inputs become small corner
     * icons.
     */
    public static final class Unlock {
        public final Icon icon;
        public final List<ItemStack> corners;
        public final @Nullable Recipe<?> recipe;

        private Unlock(Icon icon, List<ItemStack> corners, @Nullable Recipe<?> recipe) {
            this.icon = icon;
            this.corners = corners;
            this.recipe = recipe;
        }
    }

    public static final class TechEntry {
        public final TechTreeManager.Node node;
        public final ResearchRecipe recipe;
        public final ResourceLocation id;
        public final Component title;
        public final Component description;
        public final boolean hasDescription;
        public final Icon icon;
        public final List<CostEntry> costEntries = new ArrayList<>();
        public final List<Unlock> unlocks = new ArrayList<>();

        private TechEntry(Level level, TechTreeManager.Node node) {
            this.node = node;
            this.recipe = node.recipe;
            this.id = recipe.id;
            this.title = localized(titleKey(id), id.getPath());
            String descriptionKey = descriptionKey(id);
            this.hasDescription = I18n.exists(descriptionKey);
            this.description = hasDescription ? Component.translatable(descriptionKey) : Component.empty();

            for (int index = 0; index < recipe.ingredients.size(); index++) {
                Pair<Ingredient, Integer> pair = recipe.ingredients.get(index);
                List<ItemStack> matches = new ArrayList<>();
                for (ItemStack stack : pair.getFirst().getItems()) {
                    if (!stack.isEmpty())
                        matches.add(stack.copy());
                }
                if (!matches.isEmpty())
                    costEntries.add(CostEntry.items(matches, pair.getSecond(), index));
            }
            for (int index = 0; index < recipe.fluidIngredients.size(); index++) {
                FluidIngredient ingredient = recipe.fluidIngredients.get(index);
                List<FluidStack> matches = new ArrayList<>();
                for (FluidStack stack : ingredient.getMatchingFluidStacks()) {
                    if (!stack.isEmpty())
                        matches.add(stack.copy());
                }
                if (!matches.isEmpty())
                    costEntries.add(CostEntry.fluids(matches, ingredient.getRequiredAmount(), index));
            }
            for (ResourceLocation content : recipe.contents) {
                Unlock unlock = createUnlock(level, content);
                if (unlock != null)
                    unlocks.add(unlock);
            }

            Icon representative = null;
            if (!unlocks.isEmpty())
                representative = unlocks.get(0).icon;
            else if (!costEntries.isEmpty())
                representative = costEntries.get(0).iconAt(0.0F);
            this.icon = representative == null ? Icon.item(Items.BOOK) : representative;
        }

        @Nullable
        private static Unlock createUnlock(Level level, ResourceLocation id) {
            Recipe<?> recipe = level.getRecipeManager().byKey(id).orElse(null);
            if (recipe == null)
                return null;

            ItemStack mainItem = ItemStack.EMPTY;
            FluidStack mainFluid = FluidStack.EMPTY;

            if (recipe instanceof ProcessingRecipe<?> processing) {
                List<ProcessingOutput> results = processing.getRollableResults();
                if (!results.isEmpty())
                    mainItem = results.get(0).getStack().copy();
                if (mainItem.isEmpty()) {
                    NonNullList<FluidStack> fluidResults = processing.getFluidResults();
                    if (!fluidResults.isEmpty() && !fluidResults.get(0).isEmpty())
                        mainFluid = fluidResults.get(0).copy();
                }
            } else {
                mainItem = recipe.getResultItem(level.registryAccess());
            }

            // Machine (JEI catalyst) is shown as a corner icon; when there is no output at all it
            // becomes the main icon and the inputs are the corner icons.
            List<ItemStack> machines = CAAJEI.getCatalysts(recipe);
            ItemStack machine = machines.isEmpty() ? ItemStack.EMPTY : machines.get(0).copy();

            if (!mainItem.isEmpty()) {
                List<ItemStack> corners = machine.isEmpty() ? Collections.emptyList() : List.of(machine);
                return new Unlock(Icon.item(mainItem), corners, recipe);
            }
            if (!mainFluid.isEmpty()) {
                List<ItemStack> corners = machine.isEmpty() ? Collections.emptyList() : List.of(machine);
                return new Unlock(Icon.fluid(mainFluid), corners, recipe);
            }

            ItemStack input = firstInput(recipe);
            if (!machine.isEmpty())
                return new Unlock(Icon.item(machine), List.of(input), recipe);
            if (!input.isEmpty())
                return new Unlock(Icon.item(input), Collections.emptyList(), recipe);
            return null;
        }

        private static ItemStack firstInput(Recipe<?> recipe) {
            for (Ingredient ingredient : recipe.getIngredients()) {
                ItemStack[] items = ingredient.getItems();
                if (items.length > 0 && !items[0].isEmpty())
                    return items[0].copy();
            }
            return ItemStack.EMPTY;
        }
    }
}
