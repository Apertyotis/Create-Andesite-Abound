package net.apertyotis.createandesiteabound.content.transform;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;

public class TransformingPacket extends SimplePacketBase {

    int hotbarSlot;
    Item to;
    boolean reverse;

    public TransformingPacket(int slot, Item to, boolean reverse) {
        this.hotbarSlot = slot;
        this.to = to;
        this.reverse = reverse;
    }

    @SuppressWarnings("UnstableApiUsage")
    public TransformingPacket(FriendlyByteBuf buffer) {
        hotbarSlot = buffer.readByte();
        to = ((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getValue(buffer.readVarInt());
        reverse = buffer.readBoolean();
    }

    @SuppressWarnings("UnstableApiUsage")
    @Override
    public void write(FriendlyByteBuf buffer) {
        buffer.writeByte(hotbarSlot);
        buffer.writeVarInt(((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getID(to));
        buffer.writeBoolean(reverse);
    }

    @Override
    public boolean handle(NetworkEvent.Context context) {
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null)
                return;
            if (hotbarSlot < 0 || hotbarSlot >= 9 || to == null || to == Items.AIR)
                return;
            ItemStack selected = player.getInventory().getItem(hotbarSlot);
            if (selected.getItem() == to)
                return;
            Level level = player.level();
            Inventory inventory = player.getInventory();

            if (reverse) {
                TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, selected.getItem());
                if (recipe != null && ResearchData.canExecuteRecipe(level, player.getUUID(), recipe.id)) {
                    inventory.setItem(hotbarSlot, new ItemStack(recipe.from, selected.getCount()));
                }
            } else {
                TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, to);
                if (recipe == null || !ResearchData.canExecuteRecipe(level, player.getUUID(), recipe.id))
                    return;
                if (recipe.from == selected.getItem()) {
                    inventory.setItem(hotbarSlot, new ItemStack(to, selected.getCount()));
                } else {
                    TransformingRecipe recipe2 = TransformingRecipeManager.getRecipe(level, selected.getItem());
                    if (recipe2 != null && recipe2.from == recipe.from
                        && ResearchData.canExecuteRecipe(level, player.getUUID(), recipe2.id)) {
                        inventory.setItem(hotbarSlot, new ItemStack(to, selected.getCount()));
                    }
                }
            }
        });
        return true;
    }
}
