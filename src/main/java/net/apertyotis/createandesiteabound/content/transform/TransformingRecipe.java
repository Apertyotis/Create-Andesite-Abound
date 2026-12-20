package net.apertyotis.createandesiteabound.content.transform;

import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import javax.annotation.ParametersAreNonnullByDefault;

@MethodsReturnNonnullByDefault
@ParametersAreNonnullByDefault
public class TransformingRecipe implements Recipe<Container> {
    public ResourceLocation id;
    public Item from;
    public NonNullList<Item> to;
    public String groupName;
    public boolean mini;

    public TransformingRecipe(ResourceLocation id, Item from, NonNullList<Item> to, String groupName, boolean mini) {
        this.id = id;
        this.from = from;
        this.to = to;
        this.groupName = groupName;
        this.mini = mini;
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
    public boolean canCraftInDimensions(int pWidth, int pHeight) {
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
        return AllRecipeTypes.TRANSFORMING.getSerializer();
    }

    @Override
    public RecipeType<?> getType() {
        return AllRecipeTypes.TRANSFORMING.getType();
    }

}
