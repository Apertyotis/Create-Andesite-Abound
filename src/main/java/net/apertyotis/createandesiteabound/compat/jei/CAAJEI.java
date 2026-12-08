package net.apertyotis.createandesiteabound.compat.jei;


import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.compat.jei.*;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.apertyotis.createandesiteabound.compat.Mods;
import net.apertyotis.createandesiteabound.compat.beyonddimensions.NetGhostSupplyHandler;
import net.apertyotis.createandesiteabound.compat.sophisticatedbackpacks.BackpackGhostSupplyHandler;
import net.apertyotis.createandesiteabound.content.burner.LiquidBurningRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@SuppressWarnings({"removal", "unused"})
@JeiPlugin
public class CAAJEI implements IModPlugin {
    @SuppressWarnings("removal")
    private static final ResourceLocation ID = new ResourceLocation(MOD_ID, "jei_plugin");
    private static final List<CreateRecipeCategory<?>> ALL = new ArrayList<>();
    public IIngredientManager ingredientManager;

    @Override
    public @NotNull ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        ALL.clear();

        builder(LiquidBurningRecipe.class)
            .emptyBackground(177, 53)
            .itemIcon(AllBlocks.BLAZE_BURNER.get())
            .catalyst(AllBlocks.BLAZE_BURNER::get)
            .addTypedRecipes(AllRecipeTypes.LIQUID_BURNING::type)
            .build("liquid_burning", LiquidBurningCategory::new);

        builder(ConversionRecipe.class)
            .addRecipes(() -> SchematicPolishingCategory.RECIPES)
            .catalyst(AllItems.SCHEMATIC::get)
            .catalyst(net.apertyotis.createandesiteabound.AllItems.SIMPLE_WRAPPER::get)
            .emptyBackground(177, 55)
            .build("schematic_polishing", SchematicPolishingCategory::new);

        registration.addRecipeCategories(ALL.toArray(IRecipeCategory[]::new));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ingredientManager = registration.getIngredientManager();
        ALL.forEach(c -> c.registerRecipes(registration));
    }

    @Override
    public void registerRecipeCatalysts(@NotNull IRecipeCatalystRegistration registration) {
        ALL.forEach(c -> c.registerCatalysts(registration));
    }

    @Override
    public void registerGuiHandlers(@NotNull IGuiHandlerRegistration registration) {
        Mods.SophisticatedBackpacks.executeIfInstalled(
            () -> () -> BackpackGhostSupplyHandler.register(registration));
        Mods.BeyondDimensions.executeIfInstalled(
            () -> () -> NetGhostSupplyHandler.register(registration));
    }

    @SuppressWarnings("SameParameterValue")
    private <T extends Recipe<?>> CategoryBuilder<T> builder(Class<? extends T> clazz) {
        return new CategoryBuilder<>(clazz);
    }

    private static class CategoryBuilder<T extends Recipe<?>> {

        private final Class<? extends T> recipeClass;

        private IDrawable background;
        private IDrawable icon;

        private final List<Consumer<List<T>>> recipeListConsumers = new ArrayList<>();
        private final List<Supplier<? extends ItemStack>> catalysts = new ArrayList<>();

        public CategoryBuilder(Class<? extends T> recipeClass) {
            this.recipeClass = recipeClass;
        }

        public CategoryBuilder<T> addRecipeListConsumer(Consumer<List<T>> consumer) {
            recipeListConsumers.add(consumer);
            return this;
        }

        public CategoryBuilder<T> addRecipes(Supplier<Collection<? extends T>> collection) {
            return addRecipeListConsumer(recipes -> recipes.addAll(collection.get()));
        }

        public CategoryBuilder<T> addTypedRecipes(Supplier<RecipeType<? extends T>> recipeType) {
            return addRecipeListConsumer(recipes -> CreateJEI.<T>consumeTypedRecipes(recipes::add, recipeType.get()));
        }

        public CategoryBuilder<T> catalystStack(Supplier<ItemStack> supplier) {
            catalysts.add(supplier);
            return this;
        }

        public CategoryBuilder<T> catalyst(Supplier<ItemLike> supplier) {
            return catalystStack(() -> new ItemStack(supplier.get()
                .asItem()));
        }

        public CategoryBuilder<T> icon(IDrawable icon) {
            this.icon = icon;
            return this;
        }

        public CategoryBuilder<T> itemIcon(ItemLike item) {
            return icon(new ItemIcon(() -> new ItemStack(item)));
        }

        public CategoryBuilder<T> background(IDrawable background) {
            this.background = background;
            return this;
        }

        public CategoryBuilder<T> emptyBackground(int width, int height) {
            return background(new EmptyBackground(width, height));
        }

        public void build(String name, CreateRecipeCategory.Factory<T> factory) {
            Supplier<List<T>> recipesSupplier;
            recipesSupplier = () -> {
                List<T> recipes = new ArrayList<>();
                for (Consumer<List<T>> consumer : recipeListConsumers)
                    consumer.accept(recipes);
                return recipes;
            };

            CreateRecipeCategory.Info<T> info = new CreateRecipeCategory.Info<>(
                new mezz.jei.api.recipe.RecipeType<>(new ResourceLocation(MOD_ID, name), recipeClass),
                Component.translatable("caa.recipe." + name), background, icon, recipesSupplier, catalysts);
            ALL.add(factory.create(info));
        }
    }

    private static final Map<RecipeType<?>, List<ItemStack>> CACHE = new IdentityHashMap<>();

    private static IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(@NotNull IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    public static boolean isAvailable() {
        return runtime != null;
    }

    /**
     * Equivalent to pressing JEI's "show recipes" (R) on an item in an inventory.
     */
    public static void showRecipesForItem(ItemStack stack) {
        if (stack.isEmpty() || runtime == null)
            return;
        try {
            IFocus<ItemStack> focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, stack);
            runtime.getRecipesGui().show(focus);
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Equivalent to pressing JEI's "show recipes" (R) on a fluid.
     */
    public static void showRecipesForFluid(FluidStack stack) {
        if (stack.isEmpty() || runtime == null)
            return;
        try {
            IFocus<FluidStack> focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, ForgeTypes.FLUID_STACK, stack);
            runtime.getRecipesGui().show(focus);
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * Opens JEI on the exact recipe, like clicking a recipe bookmark.
     */
    public static void showRecipe(Recipe<?> recipe, @Nullable RegistryAccess registries) {
        IJeiRuntime current = runtime;
        if (current == null || recipe == null)
            return;
        try {
            IRecipeManager manager = current.getRecipeManager();
            Optional<mezz.jei.api.recipe.RecipeType<?>> jeiType = resolveType(manager, recipe);
            if (jeiType.isPresent()) {
                IRecipeCategory<?> category = getCategory(manager, jeiType.get());
                if (category != null)
                    showSpecificRecipe(current, category, recipe);
            }
        } catch (RuntimeException ignored) {
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void showSpecificRecipe(IJeiRuntime runtime, IRecipeCategory<?> category, Recipe<?> recipe) {
        runtime.getRecipesGui().showRecipes((IRecipeCategory) category, List.of(recipe), List.of());
    }

    private static @Nullable <T> IRecipeCategory<T> getCategory(IRecipeManager manager, mezz.jei.api.recipe.RecipeType<T> type) {
        try {
            return manager.getRecipeCategory(type);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * @return the item catalysts JEI knows for the recipe's category, or an empty list when JEI is
     * not available or the category could not be resolved
     */
    public static List<ItemStack> getCatalysts(Recipe<?> recipe) {
        if (runtime == null)
            return Collections.emptyList();

        net.minecraft.world.item.crafting.RecipeType<?> type = recipe.getType();
        synchronized (CACHE) {
            List<ItemStack> cached = CACHE.get(type);
            if (cached != null)
                return cached;
        }

        List<ItemStack> found = lookup(runtime, recipe);
        if (found == null)
            return Collections.emptyList();

        synchronized (CACHE) {
            CACHE.put(type, found);
        }
        return found;
    }

    private static @Nullable List<ItemStack> lookup(IJeiRuntime runtime, Recipe<?> recipe) {
        try {
            IRecipeManager manager = runtime.getRecipeManager();
            Optional<mezz.jei.api.recipe.RecipeType<?>> jeiType = resolveType(manager, recipe);
            if (jeiType.isEmpty())
                return null;
            return manager.createRecipeCatalystLookup(jeiType.get())
                .getItemStack()
                .filter(stack -> !stack.isEmpty())
                .limit(8)
                .toList();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Optional<mezz.jei.api.recipe.RecipeType<?>> resolveType(IRecipeManager manager, Recipe<?> recipe) {
        // Convention: JEI category UIDs match the recipe type's registry name.
        ResourceLocation uid = ForgeRegistries.RECIPE_TYPES.getKey(recipe.getType());
        if (uid != null) {
            Optional<mezz.jei.api.recipe.RecipeType<?>> byUid = manager.getRecipeType(uid);
            if (byUid.isPresent())
                return byUid;
        }

        // Fallback for mods whose JEI category UID differs from the recipe registry name.
        Class<?> recipeClass = recipe.getClass();
        return manager.createRecipeCategoryLookup()
            .get()
            .<mezz.jei.api.recipe.RecipeType<?>>map(IRecipeCategory::getRecipeType)
            .filter(type -> type.getRecipeClass().isAssignableFrom(recipeClass))
            .findFirst();
    }
}