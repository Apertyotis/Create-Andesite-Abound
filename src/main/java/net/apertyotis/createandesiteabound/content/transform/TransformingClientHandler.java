package net.apertyotis.createandesiteabound.content.transform;

import com.simibubi.create.foundation.utility.RaycastHelper;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.CreateAndesiteAbound;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

@Mod.EventBusSubscriber(modid = CreateAndesiteAbound.MOD_ID, value = Dist.CLIENT)
public class TransformingClientHandler {

    private static TransformingScreen.TabEntry createTab(Level level, UUID player, int slot, Item item) {
        if (item == Items.AIR)
            return null;
        List<TransformingRecipe> recipes = TransformingRecipeManager.getRecipes(level, item);
        if (!recipes.isEmpty()) {
            return new TransformingScreen.TabEntry(item, item, slot, false);
        } else {
            TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, item);
            if (recipe != null && ResearchData.canExecuteRecipe(level, player, recipe.id)) {
                return new TransformingScreen.TabEntry(recipe.from, item, slot, true);
            }
        }
        return null;
    }

    public static void openMenu() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (level == null || player == null || mc.screen != null)
            return;

        Inventory inventory = player.getInventory();
        List<TransformingScreen.TabEntry> tabs = new ArrayList<>();
        Map<Item, TransformingScreen.TabEntry> added = new IdentityHashMap<>();
        ItemStack held = inventory.getItem(inventory.selected);
        TransformingScreen.TabEntry first = createTab(level, player.getUUID(), inventory.selected, held.getItem());
        if (first != null) {
            tabs.add(first);
            added.put(first.from, first);
        }
        for (int i = 0; i < 36; i++) {
            if (i == inventory.selected)
                continue;
            TransformingScreen.TabEntry entry = createTab(level, player.getUUID(), i, inventory.getItem(i).getItem());
            if (entry == null)
                continue;
            TransformingScreen.TabEntry addedEntry = added.get(entry.from);
            if (addedEntry == null) {
                added.put(entry.from, entry);
                tabs.add(entry);
            } else {
                if (entry.showReverse)
                    addedEntry.showReverse = true;
                if (addedEntry.from != addedEntry.inSlot && entry.from == entry.inSlot) {
                    addedEntry.inSlot = entry.inSlot;
                    addedEntry.slot = entry.slot;
                }
            }
            if (tabs.size() >= TransformingScreen.MAX_TABS)
                break;
        }

        if (!tabs.isEmpty())
            mc.setScreen(new TransformingScreen(tabs));
    }

    public static boolean onMiddleClick(int button, boolean pressed) {
        if (button != 2 || !pressed)
            return false;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        Player player = mc.player;
        if (level == null || player == null || !player.getMainHandItem().isEmpty() || player.getAbilities().instabuild)
            return false;

        BlockHitResult hit = RaycastHelper.rayTraceRange(level, player, player.getBlockReach());
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            ItemStack stack = state.getCloneItemStack(hit, level, pos, player);
            TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, stack.getItem());
            if (recipe == null || !ResearchData.canExecuteRecipe(level, player.getUUID(), recipe.id))
                return false;
            Inventory inventory = player.getInventory();
            int slot = -1;
            for (int i = 0; i < 36; i++) {
                ItemStack inSlot = inventory.getItem(i);
                if (inSlot.isEmpty())
                    continue;
                if (inSlot.getItem() == recipe.from) {
                    slot = i;
                    break;
                }
                if (slot != -1)
                    continue;
                TransformingRecipe recipe2 = TransformingRecipeManager.getRecipe(level, inSlot.getItem());
                if (recipe2 != null && recipe2.from == recipe.from
                    && ResearchData.canExecuteRecipe(level, player.getUUID(), recipe2.id)
                ) {
                    slot = i;
                }
            }
            if (slot != -1) {
                AllPackets.getChannel().sendToServer(new TransformingPacket(slot, stack.getItem(), false));
                return true;
            }
        }
        return false;
    }
}
