package net.apertyotis.createandesiteabound.content.research.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.Pair;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.fluids.FluidStack;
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
        NonNullList<ResearchRecipe.DisplayEntry> display = NonNullList.create();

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

        if (json.has("display")) {
            for (JsonElement e: GsonHelper.getAsJsonArray(json, "display")) {
                ResourceLocation displayId = new ResourceLocation(GsonHelper.getAsString(e.getAsJsonObject(), "id"));
                ResearchRecipe.DisplayIcon icon = getIcon(e);
                Component title = null;
                if (e.getAsJsonObject().has("title"))
                    title = Component.Serializer.fromJson(e.getAsJsonObject().get("title"));
                title = title == null ? Component.empty() : title;
                String jeiTypeStr = GsonHelper.getAsString((JsonObject) e, "jei_type", null);
                ResourceLocation jeiType = jeiTypeStr == null ? null : new ResourceLocation(jeiTypeStr);
                display.add(new ResearchRecipe.DisplayEntry(displayId, jeiType, icon, title));
            }
        }

        ResearchRecipe.DisplayIcon icon = getIcon(json);

        return new ResearchRecipe(id, special, duration, totalItems, totalFluids,
            ingredients, fluidIngredients, dependencies, contents, display, icon);
    }

    private static ResearchRecipe.DisplayIcon getIcon(JsonElement jsonElement) {
        if (!jsonElement.isJsonObject())
            return null;
        JsonObject jsonObject = jsonElement.getAsJsonObject();
        if (jsonObject.has("main_icon")) {
            ResearchRecipe.DisplayIcon icon = getIconInner(jsonObject.get("main_icon"));
            if (icon != null && jsonObject.has("corner_icon")) {
                icon.corner = getIconInner(jsonObject.get("corner_icon"));
            }
            return icon;
        }
        return null;
    }

    private static ResearchRecipe.DisplayIcon getIconInner(JsonElement jsonElement) {
        if (!jsonElement.isJsonObject())
            return null;
        JsonObject jsonObject = jsonElement.getAsJsonObject();
        if (FluidIngredient.isFluidIngredient(jsonObject)) {
            jsonObject.getAsJsonObject().add("amount", new JsonPrimitive(1));
            FluidIngredient i = FluidIngredient.deserialize(jsonObject);
            for (FluidStack stack: i.getMatchingFluidStacks())
                if (!stack.isEmpty())
                    return new ResearchRecipe.DisplayIcon(null, stack, true);
        } else {
            Ingredient i = Ingredient.fromJson(jsonObject);
            for (ItemStack stack: i.getItems())
                if (!stack.isEmpty())
                    return new ResearchRecipe.DisplayIcon(stack, null, false);
        }
        return null;
    }

    @Override
    public @Nullable ResearchRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        int totalItems = 0;
        int totalFluids = 0;
        NonNullList<Pair<Ingredient, Integer>> ingredients = NonNullList.create();
        NonNullList<FluidIngredient> fluidIngredients = NonNullList.create();
        NonNullList<ResourceLocation> dependencies = NonNullList.create();
        NonNullList<ResourceLocation> contents = NonNullList.create();
        NonNullList<ResearchRecipe.DisplayEntry> display = NonNullList.create();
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
        ResearchRecipe.DisplayIcon icon = readIcon(buffer);
        int size = buffer.readVarInt();
        for (int i = 0; i < size; i++)
            dependencies.add(buffer.readResourceLocation());
        size = buffer.readVarInt();
        for (int i = 0; i < size; i++)
            contents.add(buffer.readResourceLocation());
        size = buffer.readVarInt();
        for (int i = 0; i < size; i++) {
            ResourceLocation displayId = buffer.readResourceLocation();
            ResearchRecipe.DisplayIcon displayIcon = readIcon(buffer);
            Component title = Component.empty();
            ResourceLocation jeiType = null;
            if (buffer.readBoolean())
                title = buffer.readComponent();
            if (buffer.readBoolean())
                jeiType = buffer.readResourceLocation();
            display.add(new ResearchRecipe.DisplayEntry(displayId, jeiType, displayIcon, title));
        }
        return new ResearchRecipe(id, special, duration, totalItems, totalFluids,
            ingredients, fluidIngredients, dependencies, contents, display, icon);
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
        writeIcon(buffer, recipe.icon);
        buffer.writeVarInt(recipe.dependencies.size());
        for (ResourceLocation key: recipe.dependencies)
            buffer.writeResourceLocation(key);
        buffer.writeVarInt(recipe.contents.size());
        for (ResourceLocation key: recipe.contents)
            buffer.writeResourceLocation(key);
        buffer.writeVarInt(recipe.display.size());
        for (ResearchRecipe.DisplayEntry entry: recipe.display) {
            buffer.writeResourceLocation(entry.id());
            writeIcon(buffer, entry.icon());
            if (entry.title().getString().isEmpty()) {
                buffer.writeBoolean(false);
            } else {
                buffer.writeBoolean(true);
                buffer.writeComponent(entry.title());
            }
            if (entry.jeiType() == null) {
                buffer.writeBoolean(false);
            } else {
                buffer.writeBoolean(true);
                buffer.writeResourceLocation(entry.jeiType());
            }
        }
    }

    private static void writeIcon(FriendlyByteBuf buffer, @Nullable ResearchRecipe.DisplayIcon icon) {
        if (icon == null) {
            buffer.writeBoolean(false);
            return;
        }
        buffer.writeBoolean(true);
        buffer.writeBoolean(icon.isFluid);
        if (icon.isFluid) {
            icon.fluid.writeToPacket(buffer);
        } else {
            buffer.writeItem(icon.item);
        }
        if (icon.corner == null) {
            buffer.writeBoolean(false);
            return;
        }
        buffer.writeBoolean(true);
        buffer.writeBoolean(icon.corner.isFluid);
        if (icon.corner.isFluid) {
            icon.corner.fluid.writeToPacket(buffer);
        } else {
            buffer.writeItem(icon.corner.item);
        }
    }

    private static ResearchRecipe.DisplayIcon readIcon(FriendlyByteBuf buffer) {
        if (!buffer.readBoolean())
            return null;
        ResearchRecipe.DisplayIcon icon = null;
        if (buffer.readBoolean()) {
            ItemStack item = buffer.readItem();
            if (!item.isEmpty())
                icon = new ResearchRecipe.DisplayIcon(item, null, false);
        } else {
            FluidStack fluid = FluidStack.readFromPacket(buffer);
            if (!fluid.isEmpty())
                icon = new ResearchRecipe.DisplayIcon(null, fluid, true);
        }
        if (buffer.readBoolean() && icon != null) {
            if (buffer.readBoolean()) {
                ItemStack item = buffer.readItem();
                if (!item.isEmpty())
                    icon.corner = new ResearchRecipe.DisplayIcon(item, null, false);
            } else {
                FluidStack fluid = FluidStack.readFromPacket(buffer);
                if (!fluid.isEmpty())
                    icon.corner = new ResearchRecipe.DisplayIcon(null, fluid, true);
            }
        }
        return icon;
    }
}
