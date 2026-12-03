package net.apertyotis.createandesiteabound.content.research.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.Pair;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;


@ParametersAreNonnullByDefault
public class ResearchRecipeSerializer implements RecipeSerializer<ResearchRecipe> {

    @SuppressWarnings("removal")
    @Override
    public @NotNull ResearchRecipe fromJson(ResourceLocation id, JsonObject json) {
        boolean special = GsonHelper.getAsBoolean(json, "special", false);
        int duration = 0;
        int totalItems = 0;
        int totalFluids = 0;
        NonNullList<Pair<Ingredient, Integer>> ingredients = NonNullList.create();
        NonNullList<FluidIngredient> fluidIngredients = NonNullList.create();
        NonNullList<ResourceLocation> dependencies = NonNullList.create();
        NonNullList<ResourceLocation> contents = NonNullList.create();

        if (!special) {
            duration = GsonHelper.getAsInt(json, "duration", 0);
            for (JsonElement e: GsonHelper.getAsJsonArray(json, "ingredients")) {
                if (FluidIngredient.isFluidIngredient(e)) {
                    FluidIngredient i = FluidIngredient.deserialize(e);
                    fluidIngredients.add(i);
                    totalFluids += i.getRequiredAmount();
                } else {
                    Ingredient i = Ingredient.fromJson(e);
                    int amount = e.isJsonObject() ?
                        GsonHelper.getAsInt((JsonObject) e, "amount", 1) : 1;
                    if (amount > 0 && !i.isEmpty()) {
                        ingredients.add(Pair.of(i, amount));
                        totalItems += amount;
                    }
                }
            }
        }

        for (JsonElement e: GsonHelper.getAsJsonArray(json, "dependencies")) {
            String dependence = GsonHelper.convertToString(e, "dependence");
            dependencies.add(new ResourceLocation(dependence));
        }

        for (JsonElement e: GsonHelper.getAsJsonArray(json, "contents")) {
            String content = GsonHelper.convertToString(e, "content");
            contents.add(new ResourceLocation(content));
        }

        return new ResearchRecipe(id, special, duration, totalItems, totalFluids,
            ingredients, fluidIngredients, dependencies, contents);
    }

    @Override
    public @Nullable ResearchRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        int totalItems = 0;
        int totalFluids = 0;
        NonNullList<Pair<Ingredient, Integer>> ingredients = NonNullList.create();
        NonNullList<FluidIngredient> fluidIngredients = NonNullList.create();
        NonNullList<ResourceLocation> dependencies = NonNullList.create();
        NonNullList<ResourceLocation> contents = NonNullList.create();
        int duration = 0;
        boolean special = buffer.readBoolean();
        if (!special) {
            duration = buffer.readVarInt();
            int size = buffer.readVarInt();
            for (int i = 0; i < size; i++) {
                Ingredient ingredient = Ingredient.fromNetwork(buffer);
                int amount = buffer.readVarInt();
                ingredients.add(Pair.of(ingredient, amount));
                totalItems += amount;
            }
            size = buffer.readVarInt();
            for (int i = 0; i < size; i++) {
                FluidIngredient ingredient = FluidIngredient.read(buffer);
                fluidIngredients.add(ingredient);
                totalFluids += ingredient.getRequiredAmount();
            }
        }
        int size = buffer.readVarInt();
        for (int i = 0; i < size; i++)
            dependencies.add(buffer.readResourceLocation());
        size = buffer.readVarInt();
        for (int i = 0; i < size; i++)
            contents.add(buffer.readResourceLocation());
        return new ResearchRecipe(id, special, duration, totalItems, totalFluids,
            ingredients, fluidIngredients, dependencies, contents);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buffer, ResearchRecipe recipe) {
        buffer.writeBoolean(recipe.special);
        if (!recipe.special) {
            buffer.writeVarInt(recipe.duration);
            buffer.writeVarInt(recipe.ingredients.size());
            for (Pair<Ingredient, Integer> i: recipe.ingredients) {
                i.getFirst().toNetwork(buffer);
                buffer.writeVarInt(i.getSecond());
            }
            buffer.writeVarInt(recipe.fluidIngredients.size());
            for (FluidIngredient i: recipe.fluidIngredients)
                i.write(buffer);
        }
        buffer.writeVarInt(recipe.dependencies.size());
        for (ResourceLocation key: recipe.dependencies)
            buffer.writeResourceLocation(key);
        buffer.writeVarInt(recipe.contents.size());
        for (ResourceLocation key: recipe.contents)
            buffer.writeResourceLocation(key);
    }
}
