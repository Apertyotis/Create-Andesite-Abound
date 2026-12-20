package net.apertyotis.createandesiteabound.content.transform;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
public class TransformingRecipeSerializer implements RecipeSerializer<TransformingRecipe> {
    @SuppressWarnings("removal")
    @Override
    public @NotNull TransformingRecipe fromJson(ResourceLocation id, JsonObject json) {
        ResourceLocation fromId = new ResourceLocation(GsonHelper.getAsString(json, "from"));
        Item from = ForgeRegistries.ITEMS.getValue(fromId);
        if (from == null)
            from = Items.AIR;
        NonNullList<Item> to = NonNullList.create();
        for (JsonElement e: GsonHelper.getAsJsonArray(json, "to")) {
            ResourceLocation toId = new ResourceLocation(e.getAsString());
            Item toItem = ForgeRegistries.ITEMS.getValue(toId);
            if (toItem != null && toItem != Items.AIR)
                to.add(toItem);
        }
        String groupName = GsonHelper.getAsString(json, "group_name", "");
        boolean mini = GsonHelper.getAsBoolean(json, "mini", false);
        return new TransformingRecipe(id, from, to, groupName, mini);
    }

    @SuppressWarnings("UnstableApiUsage")
    @Override
    public @Nullable TransformingRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
        Item from = ((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getValue(buffer.readVarInt());
        if (from == null || from == Items.AIR)
            return null;
        int size = buffer.readVarInt();
        NonNullList<Item> to = NonNullList.create();
        for (int i = 0; i < size; i++) {
            Item toItem = ((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getValue(buffer.readVarInt());
            if (toItem == null || toItem == Items.AIR)
                continue;
            to.add(toItem);
        }
        String groupName = buffer.readUtf();
        boolean mini = buffer.readBoolean();
        return new TransformingRecipe(id, from, to, groupName, mini);
    }

    @SuppressWarnings("UnstableApiUsage")
    @Override
    public void toNetwork(FriendlyByteBuf buffer, TransformingRecipe recipe) {
        buffer.writeVarInt(((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getID(recipe.from));
        buffer.writeVarInt(recipe.to.size());
        for (Item item: recipe.to) {
            buffer.writeVarInt(((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getID(item));
        }
        buffer.writeUtf(recipe.groupName);
        buffer.writeBoolean(recipe.mini);
    }
}
