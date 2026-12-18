package net.apertyotis.createandesiteabound.content.transform;

import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.*;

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
            } else if (entry.showReverse) {
                addedEntry.showReverse = true;
            }
            if (tabs.size() >= TransformingScreen.MAX_TABS)
                break;
        }

        if (!tabs.isEmpty())
            mc.setScreen(new TransformingScreen(tabs));
    }
}
