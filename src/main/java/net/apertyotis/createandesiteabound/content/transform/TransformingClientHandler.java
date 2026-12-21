package net.apertyotis.createandesiteabound.content.transform;

import com.simibubi.create.foundation.gui.ScreenOpener;
import com.simibubi.create.foundation.utility.RaycastHelper;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.AllKeys;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.CreateAndesiteAbound;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.foundation.RadialMenu;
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

    public static final int LRU_CAPACITY = 4;

    private static final Map<Item, List<Item>> LRUs = new IdentityHashMap<>();

    public static void onTransforming(Item from, Item to) {
        if (from == null || to == null || from == Items.AIR || to == Items.AIR)
            return;
        List<Item> table = LRUs.computeIfAbsent(from, k -> new ArrayList<>(LRU_CAPACITY + 1));
        table.remove(to);
        table.add(0, to);
        if (table.size() > LRU_CAPACITY)
            table.remove(table.size() - 1);
    }

    public static void tick() {
        if (!AllConfigs.CLIENT.SHOW_TRANSFORMING_HISTORY.get()) {
            resetHUD();
            return;
        }
        boolean leftPressed = false;
        boolean rightPressed = false;
        while (AllKeys.TRANSFORM_LEFT.consumeClick())
            leftPressed = true;
        while (AllKeys.TRANSFORM_RIGHT.consumeClick())
            rightPressed = true;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (level == null || player == null || mc.screen != null) {
            resetHUD();
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            resetHUD();
            return;
        }
        Item from = null;
        if (!TransformingRecipeManager.getRecipes(level, held.getItem()).isEmpty()) {
            from = held.getItem();
        } else {
            TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, held.getItem());
            if (recipe != null)
                from = recipe.from;
        }
        if (from == null) {
            resetHUD();
            return;
        }
        showHistory = true;
        currentTable = LRUs.computeIfAbsent(from, k -> new ArrayList<>(LRU_CAPACITY + 1));
        selectedHistory = -1;
        for (int i = 0; i < currentTable.size(); i++) {
            if (currentTable.get(i) == held.getItem()) {
                selectedHistory = i;
                break;
            }
        }

        if (currentTable.isEmpty())
            return;

        if (leftPressed) {
            int slot = Math.max(selectedHistory, 0);
            slot = (slot + currentTable.size() - 1) % currentTable.size();
            Item target = currentTable.get(slot);
            if (target != held.getItem())
                AllPackets.getChannel().sendToServer(new TransformingPacket(
                    player.getInventory().selected, target, false));
        } else if (rightPressed) {
            int slot = Math.min(selectedHistory, currentTable.size() - 1);
            slot = (slot + 1) % currentTable.size();
            Item target = currentTable.get(slot);
            if (target != held.getItem())
                AllPackets.getChannel().sendToServer(new TransformingPacket(
                    player.getInventory().selected, target, false));
        }
    }

    public static boolean showHistory = false;
    public static List<Item> currentTable = null;
    public static int selectedHistory = -1;

    private static void resetHUD() {
        showHistory = false;
        currentTable = null;
        selectedHistory = -1;
    }

    public static void onReload() {
        LRUs.clear();
        resetHUD();
    }

    private static TransformingScreen.TabEntry createTab(Level level, UUID player, int slot, Item item) {
        if (item == Items.AIR)
            return null;
        List<TransformingRecipe> recipes = TransformingRecipeManager.getRecipes(level, item);
        if (!recipes.isEmpty()) {
            for (TransformingRecipe recipe: recipes) {
                if (!recipe.mini) {
                    return new TransformingScreen.TabEntry(item, item, slot, false);
                }
            }
        } else {
            TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, item);
            if (recipe != null && !recipe.mini && ResearchData.canExecuteRecipe(level, player, recipe.id)) {
                return new TransformingScreen.TabEntry(recipe.from, item, slot, true);
            }
        }
        return null;
    }

    private static TransformingRecipe getMiniRecipe(Level level, UUID player, Item item) {
        if (item == Items.AIR)
            return null;
        List<TransformingRecipe> recipes = TransformingRecipeManager.getRecipes(level, item);
        if (!recipes.isEmpty()) {
            for (TransformingRecipe recipe: recipes) {
                if (recipe.mini && ResearchData.canExecuteRecipe(level, player, recipe.id)) {
                    return recipe;
                }
            }
        } else {
            TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, item);
            if (recipe != null && recipe.mini && ResearchData.canExecuteRecipe(level, player, recipe.id)) {
                return recipe;
            }
        }
        return null;
    }

    private static void openRadialMenu(TransformingRecipe recipe, int slot, ItemStack heldItem) {
        List<ItemStack> items = new ArrayList<>();
        int index = 0;
        for (int i = 0; i < recipe.to.size(); i++) {
            Item to = recipe.to.get(i);
            items.add(new ItemStack(to));
            if (heldItem.getItem() == to)
                index = i;
        }
        RadialMenu menu = new RadialMenu(items, i -> {
            if (i < 0 || i >= items.size())
                return;
            Item target = items.get(i).getItem();
            if (target == heldItem.getItem())
                return;
            onTransforming(recipe.from, target);
            AllPackets.getChannel().sendToServer(
                new TransformingPacket(slot, target, false));
        });
        menu.setIndex(index);
        ScreenOpener.open(menu);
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
        TransformingRecipe recipe = getMiniRecipe(level, player.getUUID(), held.getItem());
        if (recipe != null) {
            openRadialMenu(recipe, inventory.selected, held);
            return;
        }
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
                if (addedEntry.slot != inventory.selected && addedEntry.from != addedEntry.inSlot && entry.from == entry.inSlot) {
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
        if (level == null || player == null || player.getAbilities().instabuild)
            return false;

        BlockHitResult hit = RaycastHelper.rayTraceRange(level, player, player.getBlockReach());
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = hit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            ItemStack stack = state.getCloneItemStack(hit, level, pos, player);
            ItemStack held = player.getMainHandItem();
            for (int i = 0; i < 36; i++) {
                if (player.getInventory().getItem(i).getItem() == stack.getItem())
                    return false;
            }
            TransformingRecipe recipe = TransformingRecipeManager.getRecipe(level, stack.getItem());
            if (recipe == null || !ResearchData.canExecuteRecipe(level, player.getUUID(), recipe.id))
                return false;
            Inventory inventory = player.getInventory();
            int slot = -1;
            if (recipe.from == held.getItem()) {
                slot = player.getInventory().selected;
            } else {
                TransformingRecipe recipe2 = TransformingRecipeManager.getRecipe(level, held.getItem());
                if (recipe2 != null && recipe2.from == recipe.from
                    && ResearchData.canExecuteRecipe(level, player.getUUID(), recipe2.id))
                    slot = player.getInventory().selected;
            }
            if (slot == -1) {
                for (int i = 0; i < 36; i++) {
                    if (player.getInventory().selected == i)
                        continue;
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
                        && ResearchData.canExecuteRecipe(level, player.getUUID(), recipe2.id))
                        slot = i;
                }
            }
            if (slot != -1) {
                onTransforming(recipe.from, stack.getItem());
                AllPackets.getChannel().sendToServer(new TransformingPacket(slot, stack.getItem(), false));
                return true;
            }
        }
        return false;
    }
}
