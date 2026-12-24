package net.apertyotis.createandesiteabound.content.research.recipe;

import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.Pair;
import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class ResearchRecipe implements Recipe<Container> {

    public ResourceLocation id;
    public boolean special;
    public int duration;
    public int totalItems;
    public int totalFluids;
    public NonNullList<Pair<Ingredient, Integer>> ingredients;
    public NonNullList<FluidIngredient> fluidIngredients;
    public NonNullList<ResourceLocation> dependencies;
    public NonNullList<ResourceLocation> contents;
    public NonNullList<DisplayEntry> display;
    public @Nullable DisplayIcon icon;

    public static class DisplayIcon {
        public final ItemStack item;
        public final FluidStack fluid;
        public final boolean isFluid;
        public DisplayIcon corner = null;

        public DisplayIcon(@Nullable ItemStack item, @Nullable FluidStack fluid, boolean isFluid) {
            this.item = item;
            this.fluid = fluid;
            this.isFluid = isFluid;
        }
    }

    public record DisplayEntry(ResourceLocation id, @Nullable ResourceLocation jeiType, @Nullable DisplayIcon icon, Component title) {}

    public ResearchRecipe(
        ResourceLocation id, boolean special, int duration, int totalItems, int totalFluids,
        NonNullList<Pair<Ingredient, Integer>> ingredients, NonNullList<FluidIngredient> fluidIngredients,
        NonNullList<ResourceLocation> dependencies, NonNullList<ResourceLocation> contents,
        NonNullList<DisplayEntry> display, @Nullable DisplayIcon icon
    ) {
        this.id = id;
        this.special = special;
        this.duration = duration;
        this.totalItems = totalItems;
        this.totalFluids = totalFluids;
        this.ingredients = ingredients;
        this.fluidIngredients = fluidIngredients;
        this.dependencies = dependencies;
        this.contents = contents;
        this.display = display;
        this.icon = icon;
    }

    @Override
    public boolean matches(Container wrapper, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(Container wrapper, RegistryAccess registry) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registry) {
        return ItemStack.EMPTY;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return AllRecipeTypes.RESEARCH.getSerializer();
    }

    @Override
    public RecipeType<?> getType() {
        return AllRecipeTypes.RESEARCH.getType();
    }
}
