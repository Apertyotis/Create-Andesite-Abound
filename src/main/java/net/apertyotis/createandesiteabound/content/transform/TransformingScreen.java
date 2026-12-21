package net.apertyotis.createandesiteabound.content.transform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import net.apertyotis.createandesiteabound.AllKeys;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.content.research.client.Util;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@SuppressWarnings("removal")
public class TransformingScreen extends Screen {

    private static final ResourceLocation INVENTORY = new ResourceLocation("minecraft:textures/gui/container/inventory.png");
    private static final ResourceLocation BACKGROUND = new ResourceLocation("minecraft:textures/gui/demo_background.png");
    private static final ResourceLocation TABS = new ResourceLocation("minecraft:textures/gui/container/creative_inventory/tabs.png");

    public static final int MAX_TABS = 6;
    private static final int COLS = 9;
    private static final int CELL = 18;
    private static final int PAD_W = 6;
    private static final int PAD_H = 6;
    private static final int MAX_ROWS = 6;
    private static final int TAB_W = 26;
    private static final int TAB_H = 32;
    private static final int TAB_BOTTOM_MARGIN = -4;
    private static final int GRID_W = COLS * CELL;
    private static final int PAGER_H = 14;
    private static final int PANEL_W = GRID_W + PAD_W * 2;
    private static final int PANEL_H = TAB_H + TAB_BOTTOM_MARGIN + MAX_ROWS * CELL + PAD_H + PAGER_H;
    private static final int REVERSE_BTN = 22;
    private static final int REVERSE_GAP = 4;
    private static final int SELECTION_COLOR = 0xFFFFD966;

    private final List<TabEntry> tabs;
    private int currentTab;

    private boolean paging;

    private int panelX;
    private int panelY;
    private int gridX;
    private int gridY;
    private int reverseX;
    private int reverseY;
    private int pagerX;
    private int pagerY;

    private @Nullable TransformingScreen.Slot hoveredSlot;
    private boolean hoveringReverse;
    private boolean shouldReverseAll;

    private record Slot(Item item, boolean selectable, TransformingRecipe recipe, ItemStack icon, ResourceLocation research) {}

    public static class TabEntry {
        Item from;
        Item inSlot;
        int slot;
        boolean showReverse;
        private final ItemStack icon;
        private final List<List<Slot>> rows = new ArrayList<>();
        private int pageCount;
        private int page;
        TabEntry(Item from, Item inSlot, int slot, boolean showReverse) {
            this.from = from;
            this.inSlot = inSlot;
            this.slot = slot;
            this.showReverse = showReverse;
            icon = new ItemStack(from);
        }
    }

    public TransformingScreen(List<TabEntry> tabs) {
        super(Component.empty());

        this.tabs = tabs;
        this.currentTab = 0;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        Player player = mc.player;
        UUID playerId = player == null ? null : player.getUUID();

        for (TabEntry tab: tabs) {
            List<TransformingRecipe> mainRecipes = TransformingRecipeManager.getRecipes(level, tab.from);
            Map<String, List<Slot>> groups = new LinkedHashMap<>();
            List<Slot> lockedGroup = new ArrayList<>();
            for (TransformingRecipe recipe : mainRecipes) {
                ResourceLocation techId = TechTreeManager.belongsToWhichResearch(level, recipe.id);
                boolean unlocked = techId == null || ResearchData.isResearchComplete(level, playerId, techId);
                List<Slot> group = unlocked ? groups.computeIfAbsent(recipe.groupName, k -> new ArrayList<>()) : lockedGroup;
                for (Item item : recipe.to) {
                    if (item != Items.AIR)
                        group.add(new Slot(item, unlocked, recipe, new ItemStack(item), techId));
                }
            }

            for (List<Slot> group : groups.values()) {
                for (int i = 0; i < group.size(); i += COLS)
                    tab.rows.add(new ArrayList<>(group.subList(i, Math.min(group.size(), i + COLS))));
            }
            for (int i = 0; i < lockedGroup.size(); i += COLS)
                tab.rows.add(new ArrayList<>(lockedGroup.subList(i, Math.min(lockedGroup.size(), i + COLS))));
            tab.pageCount = Math.max(1, (tab.rows.size() - 1) / MAX_ROWS + 1);

            if (!tab.showReverse) {
                tab.page = 0;
            } else {
                int startPage = 0;
                Outer:
                for (int r = 0; r < tab.rows.size(); r++) {
                    for (Slot slot : tab.rows.get(r)) {
                        if (slot.item == tab.inSlot) {
                            startPage = r / MAX_ROWS;
                            break Outer;
                        }
                    }
                }
                tab.page = Mth.clamp(startPage, 0, tab.pageCount - 1);
            }
        }
        tickHeldItem();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
    }

    private void layout() {
        paging = tabs.get(currentTab).rows.size() > MAX_ROWS;

        panelX = (width - PANEL_W) / 2;
        panelY = (height - PANEL_H - TAB_H - TAB_BOTTOM_MARGIN) / 2;

        gridX = panelX + PAD_W;
        gridY = panelY + TAB_H + TAB_BOTTOM_MARGIN + PAD_H;

        reverseX = panelX + PANEL_W + REVERSE_GAP;
        reverseY = gridY - (REVERSE_BTN - CELL) / 2;

        pagerX = panelX + PANEL_W - PAD_W;
        pagerY = panelY + PANEL_H - PAGER_H + (PAGER_H - font.lineHeight) / 2;
    }

    @Override
    public void tick() {
        super.tick();
        tickHeldItem();
    }

    private void tickHeldItem() {
        shouldReverseAll = false;
        TabEntry tab = tabs.get(currentTab);
        if (tab.showReverse) {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                ItemStack held = player.getMainHandItem();
                if (held.getItem() == tab.from) {
                    shouldReverseAll = true;
                } else {
                    TransformingRecipe recipe = TransformingRecipeManager.getRecipe(player.level(), held.getItem());
                    if (recipe == null || recipe.from != tab.from)
                        shouldReverseAll = true;
                }
            }
        }
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics graphics) {
        graphics.fillGradient(0, 0, width, height, 0x50101010, 0x50101010);

        for (int  i = 0; i < tabs.size(); i++) {
            if (i == currentTab)
                continue;
            graphics.blit(TABS, panelX + i * TAB_W, panelY,
                0, 0, TAB_W, TAB_H, 256, 256);
        }

        // demo_background is 248 * 166
        int bgH = PANEL_H - TAB_H - TAB_BOTTOM_MARGIN;
        graphics.blit(BACKGROUND, panelX, panelY + TAB_H + TAB_BOTTOM_MARGIN,
            0, 0, PAD_W, PAD_H, 256, 256);
        graphics.blit(BACKGROUND, panelX + PAD_W, panelY + TAB_H + TAB_BOTTOM_MARGIN,
            248 - PANEL_W + PAD_W, 0, PANEL_W - PAD_W, PAD_H, 256, 256);
        graphics.blit(BACKGROUND, panelX, panelY + TAB_H + TAB_BOTTOM_MARGIN + PAD_H,
            0, 166 - bgH + PAD_H, PAD_W, bgH - PAD_H, 256, 256);
        graphics.blit(BACKGROUND, panelX + PAD_W, panelY + TAB_H + TAB_BOTTOM_MARGIN + PAD_H,
            248 - PANEL_W + PAD_W, 166 - bgH + PAD_H,
            PANEL_W - PAD_W, bgH - PAD_H, 256, 256);

        graphics.blit(TABS, panelX + currentTab * TAB_W, panelY,
            currentTab * TAB_W, TAB_H, TAB_W, TAB_H, 256, 256);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        layout();
        renderBackground(graphics);

        hoveredSlot = slotAt(mouseX, mouseY);
        hoveringReverse = false;

        for (int i = 0; i < tabs.size(); i++) {
            graphics.renderItem(tabs.get(i).icon, panelX + i * TAB_W + 5, panelY + 7);
        }

        // Grid
        TabEntry tab = tabs.get(currentTab);
        int startRow = tab.page * MAX_ROWS;
        for (int i = 0; i < MAX_ROWS; i++) {
            int rowIndex = startRow + i;
            if (rowIndex >= tab.rows.size())
                break;
            List<Slot> row = tab.rows.get(rowIndex);
            graphics.blit(INVENTORY, gridX, gridY + i * CELL, row.size() * CELL, CELL,
                7, 141, row.size() * CELL, CELL, 256, 256);
            for (int col = 0; col < row.size(); col++) {
                Slot slot = row.get(col);
                int x = gridX + col * CELL;
                int y = gridY + i * CELL;
                drawSlot(graphics, slot, x, y, i, col);
            }
        }

        // Page
        if (paging) {
            String pageText = (tab.page + 1) + "/" + tab.pageCount;
            graphics.drawString(font, pageText, pagerX - font.width(pageText), pagerY, 0xFF000000, false);
        }

        // Reverse button
        if (tab.showReverse) {
            hoveringReverse = mouseX > panelX + PANEL_W;
            drawReverseButton(graphics);
        }

        drawTooltips(graphics);
    }

    private static boolean inSlot(double mx, double my, int x, int y) {
        return mx >= x && mx < x + CELL && my >= y && my < y + CELL;
    }

    private void drawSlot(GuiGraphics graphics, Slot slot, int x, int y, int row, int col) {
        graphics.renderItem(slot.icon, x + 1, y + 1);
        if (!slot.selectable) {
            graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 200, 0x668A1A1A);
        } else if (slot == hoveredSlot) {
            graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 200, 0x40FFFFFF);
        }
        if (hoveredSlot == null || !slot.recipe.groupName.equals(hoveredSlot.recipe.groupName))
            return;
        if (!isHoveredGroup(row - 1, col))
            graphics.fill(x, y, x + CELL, y + 1, 250, SELECTION_COLOR);
        if (!isHoveredGroup(row + 1, col))
            graphics.fill(x, y + CELL - 1, x + CELL, y + CELL, 250, SELECTION_COLOR);
        if (!isHoveredGroup(row, col - 1))
            graphics.fill(x, y, x + 1, y + CELL, 250, SELECTION_COLOR);
        if (!isHoveredGroup(row, col + 1))
            graphics.fill(x + CELL - 1, y, x + CELL, y + CELL, 250, SELECTION_COLOR);
    }

    private boolean isHoveredGroup(int i, int j) {
        if (hoveredSlot == null || i < 0 || i >= MAX_ROWS || j < 0)
            return false;
        TabEntry tab = tabs.get(currentTab);
        int row = tab.page * MAX_ROWS + i;
        if (row >= tab.rows.size() || j >= tab.rows.get(row).size())
            return false;
        return tab.rows.get(row).get(j).recipe.groupName.equals(hoveredSlot.recipe.groupName);
    }

    private void drawReverseButton(GuiGraphics graphics) {
        if (!tabs.get(currentTab).showReverse)
            return;

        AllGuiTextures.TOOLBELT_SLOT.render(graphics, reverseX, reverseY);
        if (shouldReverseAll)
            AllIcons.I_TOOLBOX.render(graphics, reverseX + 3, reverseY + 3);
        else
            AllIcons.I_FLIP.render(graphics, reverseX + 3, reverseY + 3);

        if (hoveringReverse)
            AllGuiTextures.TOOLBELT_SLOT_HIGHLIGHT.render(graphics, reverseX - 1, reverseY - 1);
    }

    private void drawTooltips(GuiGraphics graphics) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate((float) width / 2, panelY + PANEL_H + PAD_H, 0);
        if (hoveredSlot != null) {
            Component name = hoveredSlot.item.getDescription();
            int l = font.width(name);
            graphics.drawString(font, name, Math.round(-l / 2f), 0, 0xFFFFFF, false);
            if (!hoveredSlot.selectable) {
                Component locked = Component
                    .translatable("caa.research.ui.requirement")
                    .append(Util.getTitle(hoveredSlot.research))
                    .withStyle(ChatFormatting.RED);
                l = font.width(locked);
                graphics.drawString(font, locked, Math.round(-l / 2f), font.lineHeight, 0xFFFFFF, false);
            }
            return;
        }

        if (hoveringReverse && tabs.get(currentTab).showReverse) {
            Component restore = Component
                .translatable(shouldReverseAll ? "caa.transform.ui.restore_all" : "caa.transform.ui.restore")
                .withStyle(ChatFormatting.YELLOW);
            int l = font.width(restore);
            graphics.drawString(font, restore, Math.round(-l / 2f), 0, 0xFFFFFF, false);
        }
        pose.popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0)
            return super.mouseClicked(mouseX, mouseY, button);
        layout();
        TabEntry tab = tabs.get(currentTab);

        if (tab.showReverse && mouseX > panelX + PANEL_W) {
            AllPackets.getChannel().sendToServer(new TransformingPacket(
                shouldReverseAll ? 36 : tab.slot, tab.from, true));
            onClose();
            return true;
        }

        for (int i = 0; i < tabs.size(); i++) {
            int x = panelX + i * TAB_W;
            int y = panelY + 2;
            if (mouseX > x && mouseX < x + TAB_W && mouseY > y && mouseY < y + TAB_W) {
                currentTab = i;
                return true;
            }
        }

        Slot clicked = slotAt(mouseX, mouseY);
        if (clicked != null && clicked.selectable) {
            TransformingClientHandler.onTransforming(clicked.recipe.from, clicked.item);
            AllPackets.getChannel().sendToServer(new TransformingPacket(tab.slot, clicked.item, false));
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private @Nullable Slot slotAt(double mouseX, double mouseY) {
        TabEntry tab = tabs.get(currentTab);
        int startRow = tab.page * MAX_ROWS;
        for (int i = 0; i < MAX_ROWS; i++) {
            int rowIndex = startRow + i;
            if (rowIndex >= tab.rows.size())
                break;
            List<Slot> row = tab.rows.get(rowIndex);
            for (int col = 0; col < row.size(); col++) {
                int x = gridX + col * CELL;
                int y = gridY + i * CELL;
                if (inSlot(mouseX, mouseY, x, y))
                    return row.get(col);
            }
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (paging) {
            TabEntry tab = tabs.get(currentTab);
            if (delta > 0 && tab.page > 0)
                tab.page--;
            else if (delta < 0 && tab.page < tab.pageCount - 1)
                tab.page++;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (AllKeys.TRANSFORM_MENU.matches(keyCode, scanCode)
            || Minecraft.getInstance().options.keyInventory.matches(keyCode, scanCode)
        ) {
            onClose();
            return true;
        }
        KeyMapping[] hotbarBinds = Minecraft.getInstance().options.keyHotbarSlots;
        for (int i = 0; i < hotbarBinds.length && i < MAX_TABS && i < tabs.size(); i++) {
            if (hotbarBinds[i].matches(keyCode, scanCode)) {
                currentTab = i;
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
