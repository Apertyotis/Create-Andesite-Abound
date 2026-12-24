package net.apertyotis.createandesiteabound.compat.jei;


import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.compat.jei.*;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.kinetics.mixer.CompactingRecipe;
import com.simibubi.create.content.kinetics.saw.CuttingRecipe;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.apertyotis.createandesiteabound.compat.create.AllCreateDurations;
import net.apertyotis.createandesiteabound.compat.createaddition.AllCCADurations;
import net.apertyotis.createandesiteabound.compat.createdieselgenerators.AllCDGDurations;
import net.apertyotis.createandesiteabound.compat.createoreexcavation.AllCOEDurations;
import net.apertyotis.createandesiteabound.compat.vintageimprovements.AllVIDurations;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.library.focus.FocusGroup;
import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.apertyotis.createandesiteabound.compat.Mods;
import net.apertyotis.createandesiteabound.compat.custommachinery.MachineResearchPositions;
import net.apertyotis.createandesiteabound.compat.beyonddimensions.NetGhostSupplyHandler;
import net.apertyotis.createandesiteabound.compat.custommachinery.CMJEI;
import net.apertyotis.createandesiteabound.compat.sophisticatedbackpacks.BackpackGhostSupplyHandler;
import net.apertyotis.createandesiteabound.content.burner.LiquidBurningRecipe;
import net.minecraft.client.gui.navigation.ScreenRectangle;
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
            .addTypedRecipes(AllRecipeTypes.LIQUID_BURNING::getType)
            .build("liquid_burning", LiquidBurningCategory::new);

        builder(BasinRecipe.class)
            .emptyBackground(177, 100)
            .doubleItemIcon(AllBlocks.BASIN.get(), net.apertyotis.createandesiteabound.AllBlocks.LID.get())
            .catalyst(net.apertyotis.createandesiteabound.AllBlocks.LID::get)
            .catalyst(AllBlocks.BASIN::get)
            .addTypedRecipes(AllRecipeTypes.MELTING::getType)
            .build("melting", PotCookingCategory::new);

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
    public void registerAdvanced(@NotNull IAdvancedRegistration registration) {
        ResearchWidget.register();
        Mods.CustomMachinery.executeIfInstalled(() -> MachineResearchPositions::register);
        ProcessingWidget.clearRegistrations();
        ProcessingWidget.add(new ResourceLocation(MOD_ID, "melting"), ProcessingWidget.Params.of(
            ProcessingRecipe.class, new ScreenRectangle(91, 42, 29, 30), ProcessingWidget::processingDuration));

        AllCreateDurations.register();
        Mods.CreateAddition.executeIfInstalled(() -> AllCCADurations::register);
        Mods.CreateDieselGenerators.executeIfInstalled(() -> AllCDGDurations::register);
        Mods.CreateOreExcavation.executeIfInstalled(() -> AllCOEDurations::register);
        Mods.VintageImprovements.executeIfInstalled(() -> AllVIDurations::register);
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

        public CategoryBuilder<T> doubleItemIcon(ItemLike item1, ItemLike item2) {
            icon(new DoubleItemIcon(() -> new ItemStack(item1), () -> new ItemStack(item2)));
            return this;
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

    private static final Map<mezz.jei.api.recipe.RecipeType<?>, List<ItemStack>> CACHE = new IdentityHashMap<>();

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

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static IRecipeSlotsView getSlotView(Object recipe, @Nullable ResourceLocation jeiType) {
        if (runtime == null || recipe == null)
            return null;
        IRecipeManager manager = runtime.getRecipeManager();

        Optional<mezz.jei.api.recipe.RecipeType<?>> type = resolveType(manager, recipe, jeiType);
        if (type.isEmpty())
            return null;
        IIngredientManager ingredientManager = runtime.getIngredientManager();
        IFocusGroup focuses = FocusGroup.EMPTY;
        IRecipeCategory<?> category = manager.getRecipeCategory(type.get());

        Optional<IRecipeLayoutDrawable<?>> drawable =
            manager.createRecipeLayoutDrawable((IRecipeCategory) category, recipe, focuses);
        if (drawable.isEmpty())
            return null;
        return drawable.get().getRecipeSlotsView();
    }

    /**
     * Opens JEI on the exact recipe, like clicking a recipe bookmark.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void showRecipe(Object recipe, @Nullable ResourceLocation jeiType) {
        if (runtime == null || recipe == null)
            return;
        try {
            IRecipeManager manager = runtime.getRecipeManager();
            Optional<mezz.jei.api.recipe.RecipeType<?>> type = resolveType(manager, recipe, jeiType);
            if (type.isPresent()) {
                IRecipeCategory<?> category = manager.getRecipeCategory(type.get());
                runtime.getRecipesGui().showRecipes((IRecipeCategory) category, List.of(recipe), List.of());
            }
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * @return the item catalysts JEI knows for the recipe's category, or an empty list when JEI is
     * not available or the category could not be resolved
     */
    public static List<ItemStack> getCatalysts(@Nullable Object recipe, @Nullable ResourceLocation jeiType) {
        if (runtime == null)
            return Collections.emptyList();

        IRecipeManager manager = runtime.getRecipeManager();
        Optional<mezz.jei.api.recipe.RecipeType<?>> type = resolveType(manager, recipe, jeiType);
        if (type.isEmpty())
            return Collections.emptyList();
        synchronized (CACHE) {
            List<ItemStack> cached = CACHE.get(type.get());
            if (cached != null)
                return cached;
        }

        List<ItemStack> found;
        try {
            found = manager.createRecipeCatalystLookup(type.get())
                .getItemStack()
                .filter(stack -> !stack.isEmpty())
                .limit(8)
                .toList();
        } catch (RuntimeException e) {
            found = null;
        }

        if (found == null)
            return Collections.emptyList();

        synchronized (CACHE) {
            CACHE.put(type.get(), found);
        }
        return found;
    }

    public static Component getRecipeTitle(@Nullable Object recipe, @Nullable ResourceLocation jeiType) {
        if (runtime == null)
            return Component.empty();

        IRecipeManager manager = runtime.getRecipeManager();
        Optional<mezz.jei.api.recipe.RecipeType<?>> type = resolveType(manager, recipe, jeiType);
        if (type.isEmpty())
            return Component.empty();
        IRecipeCategory<?> category = manager.getRecipeCategory(type.get());
        return category.getTitle();
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static Object getJeiRecipe(ResourceLocation recipeId, ResourceLocation jeiType) {
        if (runtime == null || recipeId == null || jeiType == null)
            return null;

        IRecipeManager manager = runtime.getRecipeManager();
        Optional<mezz.jei.api.recipe.RecipeType<?>> type = resolveType(manager, null, jeiType);
        if (type.isEmpty())
            return null;

        IRecipeCategory category = manager.getRecipeCategory(type.get());
        return manager.createRecipeLookup(type.get())
            .get()
            .filter(recipe -> recipeId.equals(category.getRegistryName(recipe)))
            .findAny()
            .orElse(null);
    }

    private static Optional<mezz.jei.api.recipe.RecipeType<?>> resolveType(
        IRecipeManager manager, @Nullable Object recipe, @Nullable ResourceLocation jeiType) {
        if (jeiType != null)
            return manager.getRecipeType(jeiType);
        if (!(recipe instanceof Recipe<?> vanillaRecipe))
            return Optional.empty();
        // CM 机器只能共用 RecipeType，通过 MachineID 创建 JEI RecipeType
        ResourceLocation uid = Mods.CustomMachinery.runIfInstalled(() -> () -> CMJEI.resolveType(vanillaRecipe)).orElse(null);
        if (uid != null) {
            return manager.getRecipeType(uid);
        }
        if (recipe instanceof CompactingRecipe) {
            uid = new ResourceLocation("create:packing");
        } else if (recipe instanceof FillingRecipe) {
            uid = new ResourceLocation("create:spout_filling");
        } else if (recipe instanceof EmptyingRecipe) {
            uid = new ResourceLocation("create:draining");
        } else if (recipe instanceof CuttingRecipe) {
            uid = new ResourceLocation("create:sawing");
        } else {
            // 假设：通常配方使用原版 RecipeType 创建 JEI RecipeType
            uid = ForgeRegistries.RECIPE_TYPES.getKey(vanillaRecipe.getType());
        }
        if (uid != null) {
            Optional<mezz.jei.api.recipe.RecipeType<?>> byUid = manager.getRecipeType(uid);
            if (byUid.isPresent())
                return byUid;
        }
        return Optional.empty();
    }
}