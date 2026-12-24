package net.apertyotis.createandesiteabound.content.research.client;

import com.mojang.datafixers.util.Either;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.AnimationTickHolder;
import com.simibubi.create.foundation.utility.Pair;
import net.apertyotis.createandesiteabound.compat.jei.CAAJEI;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.*;

/**
 * Recipe-derived display definitions for the research UI.
 *
 * <p>Recipe-derived data (tree structure, icons, costs, unlocks) is built once when the screen
 * opens or recipes are reloaded. Dynamic progress and queue state are captured separately by
 * {@link ResearchPresentation}; user interaction state belongs to {@link ResearchViewState}.
 */
public final class ResearchViewModel {
    private ResearchViewModel() {}

    public static List<TechEntry> collect(Level level) {
        Set<TechTreeManager.Node> nodes = TechTreeLayout.getNodesMap().keySet();
        List<TechEntry> entries = new ArrayList<>(nodes.size());
        for (TechTreeManager.Node node: nodes)
            entries.add(new TechEntry(level, node));
        return entries;
    }

    public static final class Icon {
        public static final Icon EMPTY = new Icon(null, null, false);

        public final List<ItemStack> items;
        public final List<FluidStack> fluids;
        public final boolean isFluid;
        public Icon corner = EMPTY;

        private Icon(List<ItemStack> items, List<FluidStack> fluids, boolean isFluid) {
            this.items = items;
            this.fluids = fluids;
            this.isFluid = isFluid;
        }

        private static Icon item(ItemStack stack) {
            if (stack == null || stack.isEmpty())
                return EMPTY;
            return new Icon(List.of(stack), null, false);
        }

        private static Icon fluid(FluidStack fluid) {
            if (fluid == null || fluid.isEmpty())
                return EMPTY;
            return new Icon(null, List.of(fluid), true);
        }

        private static Icon of(Either<ItemStack, FluidStack> stack) {
            if (stack == null)
                return EMPTY;
            else if (stack.left().isPresent())
                return item(stack.left().get());
            else if (stack.right().isPresent())
                return fluid(stack.right().get());
            return EMPTY;
        }

        private static Icon of(Ingredient ingredient) {
            List<ItemStack> list = new ArrayList<>();
            for (ItemStack stack: ingredient.getItems()) {
                if (stack != null && !stack.isEmpty())
                    list.add(stack);
            }
            if (list.isEmpty())
                return EMPTY;
            return new Icon(Collections.unmodifiableList(list), null, false);
        }

        private static Icon of(FluidIngredient ingredient) {
            List<FluidStack> list = new ArrayList<>();
            for (FluidStack stack: ingredient.getMatchingFluidStacks()) {
                if (stack != null && !stack.isEmpty())
                    list.add(stack);
            }
            if (list.isEmpty())
                return EMPTY;
            return new Icon(null, Collections.unmodifiableList(list), true);
        }

        private static Icon of(ResearchRecipe.DisplayIcon icon) {
            if (icon == null)
                return EMPTY;
            Icon result = icon.isFluid ? of(Either.right(icon.fluid)) : of(Either.left(icon.item));
            if (result != EMPTY && icon.corner != null) {
                result.corner = icon.corner.isFluid ?
                    of(Either.right(icon.corner.fluid)) : of(Either.left(icon.corner.item));
            }
            return result;
        }

        public boolean isEmpty() {
            return this == EMPTY;
        }

        public ItemStack getItem() {
            if (this == EMPTY || isFluid)
                return ItemStack.EMPTY;
            return items.get((AnimationTickHolder.getTicks() / 20) % items.size());
        }

        public FluidStack getFluid() {
            if (this == EMPTY || !isFluid)
                return FluidStack.EMPTY;
            return fluids.get((AnimationTickHolder.getTicks() / 20) % fluids.size());
        }
    }

    public static final class CostEntry {
        public final Icon icon;
        public final int total;
        public final int index;
        public final boolean isFluid;
        private CostEntry(Icon icon, int total, int index, boolean isFluid) {
            this.icon = icon;
            this.total = total;
            this.index = index;
            this.isFluid = isFluid;
        }

        public static CostEntry items(Pair<Ingredient, Integer> ingredient, int index) {
            Icon icon = Icon.of(ingredient.getFirst());
            if (icon.isEmpty())
                return null;
            return new CostEntry(icon, ingredient.getSecond(), index, false);
        }

        public static CostEntry fluids(FluidIngredient ingredient, int index) {
            Icon icon = Icon.of(ingredient);
            if (icon.isEmpty())
                return null;
            return new CostEntry(icon, ingredient.getRequiredAmount(), index, true);
        }

        public String format(int amount) {
            if (isFluid) {
                if (total % 1000 == 0) {
                    if (amount > 0) {
                        DecimalFormat df = new DecimalFormat("0.#");
                        return df.format((float) amount / 1000) + "/" + (total / 1000) + "B";
                    } else {
                        return (total / 1000) + "B";
                    }
                } else {
                    return (amount > 0 ? amount + "/" : "") + total + "mB";
                }
            } else {
                return (amount > 0 ? amount + "/" : "") + total;
            }
        }
    }

    public static final class UnlockEntry {
        public final Icon icon;
        public final Component title;
        public final ResourceLocation recipeId;
        @Nullable public final Object recipe;
        @Nullable public final ResourceLocation jeiType;

        private UnlockEntry(
            Icon icon, Component title, ResourceLocation recipeId,
            @Nullable Object recipe, @Nullable ResourceLocation jeiType
        ) {
            this.icon = icon;
            this.title = title;
            this.recipeId = recipeId;
            this.recipe = recipe;
            this.jeiType = jeiType;
        }

        @Nullable
        private static UnlockEntry of(Level level, ResourceLocation recipeId, @Nullable Object recipe, @Nullable ResourceLocation jeiType) {
            Component name = Component.empty();
            Either<ItemStack, FluidStack> output = Util.findAnyOutput(level, recipe, jeiType);
            if (output != null)
                name = output.map(ItemStack::getDisplayName, FluidStack::getDisplayName);
            Icon main = Icon.of(output);

            List<ItemStack> machines = CAAJEI.getCatalysts(recipe, jeiType);
            if (!machines.isEmpty()) {
                Icon machine = Icon.item(machines.get(0));
                if (main.isEmpty())
                    main = machine;
                else
                    main.corner = machine;
            }

            if (main.isEmpty() || (main.corner.isEmpty() && !machines.isEmpty())) {
                Either<ItemStack, FluidStack> input = Util.findAnyInput(recipe, jeiType);
                if (input != null)
                    name = input.map(ItemStack::getDisplayName, FluidStack::getDisplayName);
                Icon icon = Icon.of(input);
                if (main.isEmpty())
                    main = icon;
                else
                    main.corner = icon;
            }

            MutableComponent title = CAAJEI.getRecipeTitle(recipe, jeiType).copy();
            if (!title.getString().isEmpty() && !name.getString().isEmpty())
                title.append(": ").append(name);


            return main.isEmpty() ? null : new UnlockEntry(main, title, recipeId, recipe, jeiType);
        }

        @Nullable
        private static UnlockEntry of(Level level, ResourceLocation id) {
            Recipe<?> recipe = level.getRecipeManager().byKey(id).orElse(null);
            if (recipe == null)
                return null;
            return of(level, id, recipe, null);
        }

        @Nullable
        private static UnlockEntry of(Level level, ResearchRecipe.DisplayEntry entry) {
            Recipe<?> vanillaRecipe = level.getRecipeManager().byKey(entry.id()).orElse(null);
            Object recipe = vanillaRecipe == null ? CAAJEI.getJeiRecipe(entry.id(), entry.jeiType()) : vanillaRecipe;
            Icon main = Icon.of(entry.icon());
            Component title = entry.title();
            if (main.isEmpty() || title.getString().isEmpty()) {
                UnlockEntry defaultEntry = of(level, entry.id(), recipe, entry.jeiType());
                if (defaultEntry == null)
                    return null;
                main = main.isEmpty() ? defaultEntry.icon : main;
                title = title.getString().isEmpty() ? defaultEntry.title : title;
            }
            return new UnlockEntry(main, title, entry.id(), recipe, entry.jeiType());
        }
    }

    public static final class TechEntry {

        public final TechTreeManager.Node node;
        public final ResearchRecipe recipe;
        public final ResourceLocation id;
        public final Component title;
        public final Component desc;
        public final boolean hasDesc;
        public final Icon icon;
        public final List<CostEntry> costs = new ArrayList<>();
        public final List<UnlockEntry> unlocks = new ArrayList<>();

        private TechEntry(Level level, TechTreeManager.Node node) {
            this.node = node;
            this.recipe = node.recipe;
            this.id = recipe.id;
            this.title = Util.getTitle(id);
            this.desc = Util.getDesc(id);
            this.hasDesc = this.desc != null;

            for (int i = 0; i < recipe.ingredients.size(); i++) {
                CostEntry entry = CostEntry.items(recipe.ingredients.get(i), i);
                if (entry != null)
                    costs.add(entry);
            }
            for (int i = 0; i < recipe.fluidIngredients.size(); i++) {
                CostEntry entry = CostEntry.fluids(recipe.fluidIngredients.get(i), i);
                if (entry != null)
                    costs.add(entry);
            }

            if (recipe.display.isEmpty()) {
                for (ResourceLocation content: recipe.contents) {
                    UnlockEntry unlock = UnlockEntry.of(level, content);
                    if (unlock != null)
                        unlocks.add(unlock);
                }
            } else {
                for (ResearchRecipe.DisplayEntry entry: recipe.display) {
                    UnlockEntry unlock = UnlockEntry.of(level, entry);
                    if (unlock != null)
                        unlocks.add(unlock);
                }
            }

            Icon main = Icon.of(recipe.icon);
            if (main.isEmpty() && !unlocks.isEmpty())
                main = unlocks.get(0).icon;
            this.icon = main.isEmpty() ? Icon.item(Items.BARRIER.getDefaultInstance()) : main;
        }
    }
}
