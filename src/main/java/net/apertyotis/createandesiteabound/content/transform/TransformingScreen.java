package net.apertyotis.createandesiteabound.content.transform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import net.apertyotis.createandesiteabound.AllKeys;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.content.research.client.Util;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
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

public class TransformingScreen extends Screen {

    @SuppressWarnings("removal")
    private static final ResourceLocation INVENTORY = new ResourceLocation("minecraft:textures/gui/container/inventory.png");

    private static final int COLS = 9;
    private static final int CELL = 18;
    private static final int PAD = 6;
    private static final int MAX_ROWS = 4;
    private static final int GRID_W = COLS * CELL;
    private static final int PANEL_W = GRID_W + PAD * 2;
    private static final int PAGER_H = 14;
    private static final int REVERSE_BTN = 20;
    private static final int REVERSE_GAP = 4;

    private record Entry(Item item, boolean selectable, TransformingRecipe recipe) {}

    private final int hotbarSlot;
    private final TransformingRecipe reverseRecipe;
    private final List<List<Entry>> rows = new ArrayList<>();

    private final int pageCount;
    private boolean paging;
    private int page;

    private int panelH;
    private int panelX;
    private int gridX;
    private int gridY;
    private int shownRows;
    private int reverseX;
    private int reverseY;
    private int pagerX;
    private int pagerY;

    private @Nullable Entry hoveredEntry;
    private boolean hoveringReverse;

    public TransformingScreen(
        List<TransformingRecipe> mainRecipes,
        @Nullable TransformingRecipe reverseRecipe, Item heldItem, int hotbarSlot
    ) {
        super(Component.empty());
        this.hotbarSlot = hotbarSlot;
        this.reverseRecipe = reverseRecipe;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        UUID playerId = mc.player == null ? null : mc.player.getUUID();

        Map<String, List<Entry>> groups = new LinkedHashMap<>();
        List<Entry> lockedGroup = new ArrayList<>();
        for (TransformingRecipe recipe: mainRecipes) {
            boolean unlocked = ResearchData.canExecuteRecipe(level, playerId, recipe.id);
            List<Entry> group = unlocked ? groups.computeIfAbsent(recipe.groupName, k -> new ArrayList<>()) : lockedGroup;
            for (Item item: recipe.to) {
                if (item != Items.AIR)
                    group.add(new Entry(item, unlocked, recipe));
            }
        }

        for (List<Entry> group: groups.values()) {
            for (int i = 0; i < group.size(); i += COLS)
                rows.add(new ArrayList<>(group.subList(i, Math.min(group.size(), i + COLS))));
        }
        for (int i = 0; i < lockedGroup.size(); i += COLS)
            rows.add(new ArrayList<>(lockedGroup.subList(i, Math.min(lockedGroup.size(), i + COLS))));
        pageCount = Math.max(1, (rows.size() - 1) / MAX_ROWS + 1);

        int startPage = 0;
        outer:
        for (int r = 0; r < rows.size(); r++) {
            for (Entry entry : rows.get(r)) {
                if (entry.item == heldItem) {
                    startPage = r / MAX_ROWS;
                    break outer;
                }
            }
        }
        page = Mth.clamp(startPage, 0, pageCount - 1);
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
        shownRows = Mth.clamp(rows.size(), 1, MAX_ROWS);
        paging = rows.size() > MAX_ROWS;
        panelH = PAD * 2 + shownRows * CELL + (paging ? PAGER_H : 0);

        panelX = (width - PANEL_W) / 2;
        int panelY = (height - panelH) / 2;
        gridX = panelX + PAD;
        gridY = panelY + PAD;

        reverseX = panelX + PANEL_W + REVERSE_GAP;
        reverseY = gridY - (REVERSE_BTN - CELL) / 2;

        pagerX = panelX + PANEL_W - PAD;
        pagerY = panelY + panelH - PAD - PAGER_H + (PAGER_H - font.lineHeight) / 2;
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);

        layout();
        hoveredEntry = null;
        hoveringReverse = false;

        graphics.fillGradient(0, 0, width, height, 0x50101010, 0x50101010);

        // Grid
        int startRow = page * MAX_ROWS;
        for (int i = 0; i < shownRows; i++) {
            int rowIndex = startRow + i;
            if (rowIndex >= rows.size())
                break;
            List<Entry> row = rows.get(rowIndex);
            graphics.blit(INVENTORY, gridX, gridY + i * CELL, row.size() * CELL, CELL,
                7, 141, row.size() * CELL, CELL, 256, 256);
            for (int col = 0; col < row.size(); col++) {
                Entry entry = row.get(col);
                int x = gridX + col * CELL;
                int y = gridY + i * CELL;
                drawSlot(graphics, entry, x, y, inSlot(mouseX, mouseY, x, y));
                if (inSlot(mouseX, mouseY, x, y))
                    hoveredEntry = entry;
            }
        }

        // Page
        if (paging) {
            String pageText = (page + 1) + "/" + pageCount;
            graphics.drawString(font, pageText, pagerX - font.width(pageText), pagerY, 0xFFB5B5B5);
        }

        // Reverse button
        if (reverseRecipe != null) {
            boolean hovered = mouseX > panelX + PANEL_W;
            drawReverseButton(graphics, hovered);
            if (hovered)
                hoveringReverse = true;
        }

        drawTooltips(graphics);
    }

    private static boolean inSlot(double mx, double my, int x, int y) {
        return mx >= x && mx < x + CELL && my >= y && my < y + CELL;
    }

    private void drawSlot(GuiGraphics graphics, Entry entry, int x, int y, boolean hovered) {
        graphics.renderItem(new ItemStack(entry.item), x + 1, y + 1);
        if (!entry.selectable) {
            graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 200, 0x668A1A1A);
        } else if (hovered) {
            graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 200, 0x40FFFFFF);
        }
    }

    private void drawReverseButton(GuiGraphics graphics, boolean hovered) {
        if (reverseRecipe == null)
            return;

        AllGuiTextures.TOOLBELT_SLOT.render(graphics, reverseX, reverseY);
        AllIcons.I_FLIP.render(graphics, reverseX + 3, reverseY + 3);
        if (hovered) {
            AllGuiTextures.TOOLBELT_SLOT_HIGHLIGHT.render(graphics, reverseX - 1, reverseY - 1);
        }
    }

    private void drawTooltips(GuiGraphics graphics) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate((float) width / 2, gridY + panelH, 0);
        if (hoveredEntry != null) {
            Component name = hoveredEntry.item.getDescription();
            int l = font.width(name);
            graphics.drawString(font, name, Math.round(-l / 2f), 0, 0xFFFFFF, false);
            if (!hoveredEntry.selectable) {
                Component locked = Component
                    .translatable("caa.research.ui.requirement", Util.getTitle(hoveredEntry.recipe.id))
                    .withStyle(ChatFormatting.RED);
                l = font.width(locked);
                graphics.drawString(font, locked, Math.round(-l / 2f), font.lineHeight, 0xFFFFFF, false);
            }
            return;
        }

        if (hoveringReverse && reverseRecipe != null) {
            Component restore = Component.translatable("caa.transform.ui.restore");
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

        if (reverseRecipe != null && mouseX > panelX + PANEL_W) {
            Item from = reverseRecipe.from;
            onClose();
            AllPackets.getChannel().sendToServer(new TransformingPacket(hotbarSlot, from, true));
            return true;
        }

        Entry clicked = entryAt(mouseX, mouseY);
        if (clicked != null && clicked.selectable) {
            Item target = clicked.item;
            onClose();
            AllPackets.getChannel().sendToServer(new TransformingPacket(hotbarSlot, target, false));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private @Nullable Entry entryAt(double mouseX, double mouseY) {
        int startRow = page * MAX_ROWS;
        for (int i = 0; i < shownRows; i++) {
            int rowIndex = startRow + i;
            if (rowIndex >= rows.size())
                break;
            List<Entry> row = rows.get(rowIndex);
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
            if (delta > 0 && page > 0)
                page--;
            else if (delta < 0 && page < pageCount - 1)
                page++;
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
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
