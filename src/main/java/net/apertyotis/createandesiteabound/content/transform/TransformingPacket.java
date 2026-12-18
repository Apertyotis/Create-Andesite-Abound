package net.apertyotis.createandesiteabound.content.transform;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.ForgeRegistry;

import java.util.UUID;

public class TransformingPacket extends SimplePacketBase {

    int slot;
    Item target;
    boolean reverse;

    public TransformingPacket(int slot, Item target, boolean reverse) {
        this.slot = slot;
        this.target = target;
        this.reverse = reverse;
    }

    @SuppressWarnings("UnstableApiUsage")
    public TransformingPacket(FriendlyByteBuf buffer) {
        slot = buffer.readVarInt();
        target = ((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getValue(buffer.readVarInt());
        reverse = buffer.readBoolean();
    }

    @SuppressWarnings("UnstableApiUsage")
    @Override
    public void write(FriendlyByteBuf buffer) {
        buffer.writeVarInt(slot);
        buffer.writeVarInt(((ForgeRegistry<Item>) ForgeRegistries.ITEMS).getID(target));
        buffer.writeBoolean(reverse);
    }

    @Override
    public boolean handle(NetworkEvent.Context context) {
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || target == null || target == Items.AIR)
                return;
            Level level = player.level();
            UUID uuid = player.getUUID();
            Inventory inventory = player.getInventory();
            ItemStack heldItem = player.getMainHandItem();

            if (slot < 0 || slot >= 36) {
                if (!reverse)
                    return;
                int total = 0;
                for (int i = 0; i < 36; i++) {
                    ItemStack inSlot = inventory.getItem(i);
                    if (inSlot.isEmpty() || inSlot.getItem() == target)
                        continue;
                    TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, inSlot.getItem());
                    if (recipe == null)
                        continue;
                    if (recipe.from == target && ResearchData.canExecuteRecipe(level, uuid, recipe.id)) {
                        total += inSlot.getCount();
                        inventory.setItem(i, ItemStack.EMPTY);
                    }
                }
                heldItem = player.getMainHandItem();
                boolean placedInHand = false;
                while (total > 0) {
                    ItemStack result = new ItemStack(target);
                    int count = Math.min(total, result.getMaxStackSize());
                    result.setCount(count);
                    total -= count;
                    if (placedInHand) {
                        inventory.placeItemBackInInventory(result);
                    } else {
                        placedInHand = true;
                        inventory.setItem(inventory.selected, result);
                    }
                }
                if (!heldItem.isEmpty() && placedInHand) {
                    inventory.placeItemBackInInventory(heldItem);
                }
            } else {
                ItemStack inSlot = inventory.getItem(slot);
                if (inSlot.isEmpty())
                    return;
                ItemStack result = null;
                if (inSlot.getItem() == target) {
                    result = inSlot;
                } else if (reverse) {
                    TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, inSlot.getItem());
                    if (recipe == null)
                        return;
                    if (recipe.from == target && ResearchData.canExecuteRecipe(level, uuid, recipe.id))
                        result = new ItemStack(target, inSlot.getCount());
                } else {
                    TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, target);
                    if (recipe == null || !ResearchData.canExecuteRecipe(level, uuid, recipe.id))
                        return;
                    if (recipe.from == inSlot.getItem()) {
                        result = new ItemStack(target, inSlot.getCount());
                    } else {
                        TransformingRecipe recipe2 = TransformingRecipeManager.getRecipe(level, inSlot.getItem());
                        if (recipe2 != null && recipe2.from == recipe.from
                            && ResearchData.canExecuteRecipe(level, uuid, recipe2.id)
                        ) {
                            result = new ItemStack(target, inSlot.getCount());
                        }
                    }
                }
                if (result == null || result.isEmpty())
                    return;
                if (slot >= 9) {
                    inventory.setItem(inventory.selected, result);
                    inventory.setItem(slot, heldItem);
                } else {
                    inventory.setItem(slot, result);
                    if (inventory.selected != slot) {
                        inventory.selected = slot;
                        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
                    }
                }
            }
        });
        return true;
    }
}
