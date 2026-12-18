package net.apertyotis.createandesiteabound.content.transform;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

@SuppressWarnings("removal")
public class TransformingHUD implements IGuiOverlay {

    public static final TransformingHUD INSTANCE = new TransformingHUD();

    private static final ResourceLocation INVENTORY = new ResourceLocation("minecraft:textures/gui/container/inventory.png");
    private static final ResourceLocation BACKGROUND = new ResourceLocation("minecraft:textures/gui/demo_background.png");

    private static final int BORDER = 4;
    private static final int CELL = 18;
    private static final int SLOTS = TransformingClientHandler.LRU_CAPACITY;
    private static final int HUD_W = BORDER * 2 + SLOTS * CELL;
    private static final int HUD_H = BORDER * 2 + CELL;
    private static final int SELECTION_COLOR = 0xFFFFD966;

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTicks, int width, int height) {
        if (!TransformingClientHandler.showHistory || Minecraft.getInstance().options.hideGui)
            return;

        int x = width / 2 + BORDER + 95;
        int y = height - HUD_H + 2;

        graphics.blit(BACKGROUND, x, y, 0, 0, BORDER, BORDER, 256, 256);
        graphics.blit(BACKGROUND, x + BORDER, y, 248 - HUD_W + BORDER, 0,
            HUD_W - BORDER, BORDER, 256, 256);
        graphics.blit(BACKGROUND, x, y + BORDER, 0, 166 - HUD_H + BORDER,
            BORDER, HUD_H - BORDER, 256, 256);
        graphics.blit(BACKGROUND, x + BORDER, y + BORDER,
            248 - HUD_W + BORDER, 166 - HUD_H + BORDER,
            HUD_W - BORDER, HUD_H - BORDER, 256, 256);

        int slotsX = x + BORDER;
        int slotsY = y + BORDER;
        graphics.blit(INVENTORY, slotsX, slotsY, SLOTS * CELL, CELL,
            7, 141, SLOTS * CELL, CELL, 256, 256);

        for (int i = 0; i < SLOTS; i++) {
            int slotX = slotsX + i * CELL;
            if (i < TransformingClientHandler.currentTable.size()) {
                Item item = TransformingClientHandler.currentTable.get(i);
                graphics.renderItem(new ItemStack(item), slotX + 1, slotsY + 1);
                if (i == TransformingClientHandler.selectedHistory) {
                    drawSelectionBox(graphics, slotX, slotsY);
                }
            }
        }
    }
    private static void drawSelectionBox(GuiGraphics graphics, int x, int y) {
        int right = x + CELL;
        int bottom = y + CELL;
        graphics.fill(x, y, right, y + 1, 200, SELECTION_COLOR);
        graphics.fill(x, bottom - 1, right, bottom, 200, SELECTION_COLOR);
        graphics.fill(x, y + 1, x + 1, bottom - 1, 200, SELECTION_COLOR);
        graphics.fill(right - 1, y + 1, right, bottom - 1, 200, SELECTION_COLOR);
    }
}