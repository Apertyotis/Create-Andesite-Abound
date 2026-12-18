package net.apertyotis.createandesiteabound.content.research.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.fluid.FluidRenderer;
import com.simibubi.create.foundation.render.RenderTypes;
import net.apertyotis.createandesiteabound.AllKeys;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.compat.jei.CAAJEI;
import net.apertyotis.createandesiteabound.content.research.client.ResearchViewModel.Icon;
import net.apertyotis.createandesiteabound.content.research.client.ResearchViewModel.UnlockEntry;
import net.apertyotis.createandesiteabound.content.research.client.ResearchViewModel.CostEntry;
import net.apertyotis.createandesiteabound.content.research.client.ResearchViewModel.TechEntry;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.network.RequestResearchDataPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Factorio-style research / technology screen.
 *
 * <p>The right side always shows only the selected technology together with its direct parents and
 * children, laid out from top to bottom. The left column holds the research queue, a scrollable
 * detail panel and a grid of all technologies.
 *
 * <p>This screen only reads client-available data (the synced research recipes). Research progress
 * providers are intentionally left as neutral placeholders; see {@link ResearchViewModel}.
 */
public class ResearchScreen extends Screen {

    private static final int MARGIN = 6;
    private static final int HEADER_H = 16;
    private static final int GAP = 4;
    private static final int QUEUE_H = 44;
    private static final int TREE_NODE_WIDTH = 36;
    private static final int TREE_NODE_BAR = 9;
    private static final int TREE_NODE_HEIGHT = TREE_NODE_WIDTH + TREE_NODE_BAR;
    private static final int TREE_H_GAP = 14;
    private static final int TREE_VIRTUAL_WIDTH = 6;
    private static final int TREE_SLIDE_MARGIN = 4;
    private static final double TREE_SNAP_DISTANCE = 6.0;
    private static final int TREE_V_GAP = 24;
    private static final int TREE_BUS_PAD = 5;
    private static final int TREE_BUS_STEP = 3;
    private static final int LIST_CELL = 28;
    private static final int LIST_GAP = 4;
    private static final int DETAIL_CELL = 16;
    private static final int DETAIL_CELL_GAP = 4;

    private static final int COL_PANEL_BG = 0xFF2B2B2B;
    private static final int COL_PANEL_BORDER = 0xFF141414;
    private static final int COL_HEADER = 0xFF393939;
    private static final int COL_TREE_BG = 0xFF24211E;
    private static final int COL_CONNECTOR = 0xFF8C877C;
    private static final int COL_SELECTED = 0xFFFFD966;

    private final @Nullable ResourceLocation initialFocus;
    private Level level;

    private final Map<ResourceLocation, TechEntry> byId = new HashMap<>();
    private List<TechEntry> sortedEntries = Collections.emptyList();
    private @Nullable ResourceLocation selected;

    private int listScroll;
    private int detailsScroll;
    private int treeScrollX;
    private int treeScrollY;

    private @Nullable TechTreeLayout cachedTreeLayout;
    private @Nullable RenderTree renderTree;
    private boolean draggingTree;
    private double treeDragStartX;
    private double treeDragStartY;
    private int treeDragStartPanX;
    private int treeDragStartPanY;

    private @Nullable ResearchViewModel.Icon hoveredIcon;
    private @Nullable ResearchViewModel.TechEntry hoveredQueueEntry;
    private @Nullable ResearchViewModel.UnlockEntry hoveredUnlockEntry;
    private int refreshCooldown = 20;
    private boolean autoSelectFromQueue = true;

    private Rect queueRect = Rect.EMPTY;
    private Rect detailsRect = Rect.EMPTY;
    private Rect listRect = Rect.EMPTY;
    private Rect treeRect = Rect.EMPTY;

    private ResearchScreen(@Nullable ResourceLocation initialFocus) {
        super(Component.translatable("caa.research.ui.title"));
        this.initialFocus = initialFocus;
    }

    @SuppressWarnings("UnstableApiUsage")
    public static void open(@Nullable ResourceLocation focus) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null)
            return;
        // Refresh the client replica before showing the screen; the UI reads it dynamically.
        AllPackets.getChannel().sendToServer(new RequestResearchDataPacket());
        ResearchScreen screen = new ResearchScreen(focus);
        if (mc.screen != null) {
            ForgeHooksClient.pushGuiLayer(mc, screen);
        } else {
            mc.setScreen(screen);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        // The research centres work once per second; refresh the client replica at the same rate.
        if (--refreshCooldown <= 0) {
            refreshCooldown = 20;
            AllPackets.getChannel().sendToServer(new RequestResearchDataPacket());
        }
        // If the queue was empty when the screen opened, select its first entry once the sync
        // arrives (unless the player already selected something).
        if (autoSelectFromQueue && level != null) {
            List<ResourceLocation> queue = Util.getQueue(level);
            if (!queue.isEmpty() && byId.containsKey(queue.get(0)))
                selectAndCenter(queue.get(0));
        }
    }

    @Override
    protected void init() {
        super.init();
        this.level = minecraft == null ? null : minecraft.level;
        rebuildData();
        layoutRects();
        ensureRenderTree();
        centerOnSelected();
    }

    private void rebuildData() {
        if (level == null) {
            sortedEntries = Collections.emptyList();
            byId.clear();
            selected = null;
            return;
        }

        List<TechEntry> entries = ResearchViewModel.collect(level);
        byId.clear();
        for (TechEntry entry : entries)
            byId.put(entry.id, entry);

        sortedEntries = new ArrayList<>(entries);
        sortedEntries.sort(Comparator.comparing(entry -> entry.title.getString().toLowerCase(Locale.ROOT)));

        if (selected == null || !byId.containsKey(selected)) {
            if (initialFocus != null && byId.containsKey(initialFocus)) {
                selected = initialFocus;
                autoSelectFromQueue = false;
            } else {
                List<ResourceLocation> queue = Util.getQueue(level);
                if (!queue.isEmpty() && byId.containsKey(queue.get(0))) {
                    selected = queue.get(0);
                    autoSelectFromQueue = false;
                } else {
                    List<TechEntry> display = displayEntries();
                    selected = display.isEmpty() ? null : display.get(0).id;
                    // The queue may only arrive with the next client sync.
                    autoSelectFromQueue = true;
                }
            }
        }
        detailsScroll = 0;
        treeScrollX = 0;
        treeScrollY = 0;
    }

    private void layoutRects() {
        int maxLeftW = Math.max(60, this.width - 84 - MARGIN * 3);
        int estimate = Mth.clamp(Math.round(this.width * 0.34F), 168, 300);

        // Snap the coarse width down to the largest width for which the tech list grid holds an
        // exact number of columns with equal empty margins on both sides.
        int limit = Math.min(estimate, maxLeftW);
        int leftW = Math.max(60, limit);
        for (int columns = 1; ; columns++) {
            int candidate = perfectListWidth(columns);
            if (candidate > limit)
                break;
            if (candidate >= 60)
                leftW = candidate;
        }

        int top = MARGIN;
        int bottom = this.height - MARGIN;

        queueRect = new Rect(MARGIN, top, leftW, Math.min(QUEUE_H, Math.max(34, (bottom - top) / 6)));
        int detailsH = Mth.clamp((bottom - top) / 4, 92, 150) + 9;
        detailsRect = new Rect(MARGIN, queueRect.bottom() + GAP, leftW, detailsH);
        int listTop = detailsRect.bottom() + GAP;
        listRect = new Rect(MARGIN, listTop, leftW, Math.max(20, bottom - listTop));

        int treeX = MARGIN + leftW + GAP;
        treeRect = new Rect(treeX, top, Math.max(60, this.width - MARGIN - treeX), Math.max(60, bottom - top));
    }

    /** Width of the tech list panel that fits {@code columns} cells with equal side margins. */
    private static int perfectListWidth(int columns) {
        int gridWidth = columns * LIST_CELL + (columns - 1) * LIST_GAP;
        // listInner insets 2px per side, and drawList pads the grid by 4px per side.
        return gridWidth + 12;
    }

    // ---------------------------------------------------------------------------------------------
    // Rendering

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.hoveredIcon = null;
        this.hoveredQueueEntry = null;
        this.hoveredUnlockEntry = null;
        layoutRects();

        graphics.fill(0, 0, this.width, this.height, 0x8C0D0D0D);

        drawQueue(graphics, mouseX, mouseY);
        drawDetails(graphics, mouseX, mouseY);
        drawList(graphics, mouseX, mouseY);
        drawTree(graphics, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);

        drawHoverTooltip(graphics, mouseX, mouseY);
    }

    private void drawPanel(GuiGraphics graphics, Rect rect, @Nullable Component title) {
        if (rect.w() <= 2 || rect.h() <= 2)
            return;
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), COL_PANEL_BORDER);
        graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1, rect.bottom() - 1, COL_PANEL_BG);
        graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1, rect.y() + 2, 0xFF484848);
        graphics.fill(rect.x() + 2, rect.y() + 2, rect.right() - 2, rect.y() + HEADER_H, COL_HEADER);
        if (title != null)
            graphics.drawString(this.font, title, rect.x() + 6, rect.y() + 5, 0xFFF0F0F0, false);
    }

    private void drawQueue(GuiGraphics graphics, int mouseX, int mouseY) {
        drawPanel(graphics, queueRect, Component.translatable("caa.research.ui.queue"));
        List<ResourceLocation> queue = level == null ? Collections.emptyList() : Util.getQueue(level);
        if (queue.isEmpty())
            return;

        int side = queueSide();
        for (int i = 0; i < queue.size(); i++) {
            Rect cell = queueCellRect(i);
            if (cell.right() > queueRect.right() - 4)
                break;
            graphics.fill(cell.x(), cell.y(), cell.right(), cell.bottom(), 0xFF171717);
            graphics.fill(cell.x() + 1, cell.y() + 1, cell.right() - 1, cell.bottom() - 1, 0xFF343434);

            TechEntry entry = byId.get(queue.get(i));
            if (entry == null)
                continue;

            int iconSize = Math.max(8, side - 4);
            renderIcon(graphics, entry.icon, cell.cx(), cell.cy(), iconSize / 16.0F);
            if (cell.contains(mouseX, mouseY)) {
                drawHoverHighlight(graphics, cell);
                this.hoveredQueueEntry = entry;
            }
        }
    }

    /** Size the square based on an estimated capacity of 6; only occupied entries are drawn. */
    private int queueSide() {
        int capacity = 6;
        int innerW = Math.max(20, queueRect.w() - 12);
        int side = Math.max(12, Math.min(24, (innerW - (capacity - 1) * GAP) / capacity));
        int top = queueRect.y() + HEADER_H + 2;
        return Math.max(8, Math.min(side, queueRect.bottom() - top - 2));
    }

    private Rect queueCellRect(int index) {
        int side = queueSide();
        return new Rect(queueRect.x() + 6 + index * (side + GAP), queueRect.y() + HEADER_H + 2, side, side);
    }

    @Nullable
    private ResearchViewModel.TechEntry queueEntryAt(double mouseX, double mouseY) {
        if (!queueRect.contains(mouseX, mouseY))
            return null;
        List<ResourceLocation> queue = Util.getQueue(level);
        for (int i = 0; i < queue.size(); i++) {
            Rect cell = queueCellRect(i);
            if (cell.right() > queueRect.right() - 4)
                break;
            if (cell.contains(mouseX, mouseY))
                return byId.get(queue.get(i));
        }
        return null;
    }

    // ---------------------------------------------------------------------------------------------
    // Details (scrollable)

    private static final class DetailsLayout {
        int costLabelY;
        int costTop;
        int unlocksLabelY;
        int unlocksTop;
        int unlockCell = DETAIL_CELL;
        int unlockGap = DETAIL_CELL_GAP;
        int unlockColumns = 1;
        int descTop;
        int height;
        final List<CostCell> costCells = new ArrayList<>();
    }

    private record CostCell(CostEntry entry, int x, int y) {}

    private DetailsLayout layoutDetails(TechEntry entry, int width) {
        DetailsLayout layout = new DetailsLayout();
        int y = 0;

        if (!entry.recipe.special) {
            layout.costLabelY = y;
            y += 10;
            layout.costTop = y;

            int cx = 0;
            int cy = y;
            boolean first = true;
            for (CostEntry cost : entry.costs) {
                int submitted = Util.getSubmitted(level, entry.id, cost);
                int cell = 19 + this.font.width(cost.format(submitted)) + 6;
                if (!first && cx + cell > width) {
                    cx = 0;
                    cy += 16;
                }
                layout.costCells.add(new CostCell(cost, cx, cy));
                cx += cell;
                first = false;
            }
            y = (layout.costCells.isEmpty() ? y : cy + 16) + 4;
        }

        layout.unlocksLabelY = y;
        y += 10;
        layout.unlocksTop = y;

        int columns = Math.max(1, (width + layout.unlockGap) / (layout.unlockCell + layout.unlockGap));
        layout.unlockColumns = columns;
        int rows = (entry.unlocks.size() + columns - 1) / columns;
        y += rows * (layout.unlockCell + layout.unlockGap);

        layout.descTop = y + 2;
        int descHeight = 0;
        if (entry.hasDesc) {
            descHeight = this.font.split(entry.desc, width).size() * 10;
        }
        layout.height = layout.descTop + descHeight;
        return layout;
    }

    private void drawDetails(GuiGraphics graphics, int mouseX, int mouseY) {
        drawPanel(graphics, detailsRect, null);
        TechEntry entry = selectedEntry();
        if (entry == null) {
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.select"),
                detailsRect.cx(), detailsRect.cy() - 4, 0xFF9A9A9A);
            return;
        }

        int x = detailsRect.x() + 6;
        int width = Math.max(20, detailsRect.w() - 12);
        int viewTop = detailsRect.y() + HEADER_H + 2;
        int viewBottom = detailsRect.bottom() - 20;
        int viewHeight = Math.max(1, viewBottom - viewTop);

        DetailsLayout layout = layoutDetails(entry, width);
        this.detailsScroll = Mth.clamp(this.detailsScroll, 0, Math.max(0, layout.height - viewHeight));

        Util.State state = Util.getState(level, entry.node);
        int yOff = viewTop - detailsScroll;

        // Fixed header, aligned with the other panels' headers.
        String title = entry.title.getString();
        graphics.drawString(this.font, this.font.plainSubstrByWidth(title, width), x,
            detailsRect.y() + 5, 0xFFF0F0F0, false);

        graphics.enableScissor(detailsRect.x() + 2, viewTop, detailsRect.right() - 2, viewBottom);

        boolean hoverArea = isInDetailsView(mouseX, mouseY, viewTop, viewBottom);

        if (!entry.recipe.special) {
            graphics.drawString(this.font, Component.translatable("caa.research.ui.cost"), x,
                yOff + layout.costLabelY, 0xFFB5B5B5, false);

            if (entry.recipe.duration > 0) {
                int submittedTime = Util.getSubmittedTime(level, entry.id, entry.recipe.duration);
                String time = formatDuration(submittedTime, entry.recipe.duration);
                graphics.drawString(this.font, time, x + width - this.font.width(time),
                    yOff + layout.costLabelY, 0xFFD8D8D8, false);
            }

            for (CostCell cell : layout.costCells) {
                int cellX = x + cell.x();
                int cellY = yOff + cell.y();
                CostEntry cost = cell.entry();
                Icon icon = cost.icon;
                Rect iconRect = new Rect(cellX, cellY, 16, 16);
                renderIcon(graphics, cost.icon, cellX + 8, cellY + 8, 1.0F);
                if (hoverArea && iconRect.contains(mouseX, mouseY)) {
                    this.hoveredIcon = icon;
                    drawHoverHighlight(graphics, iconRect);
                }
                int submitted = Util.getSubmitted(level, entry.id, cost);
                graphics.drawString(this.font, cost.format(submitted), cellX + 18, cellY + 3, 0xFFD8D8D8, false);
            }
        }

        if (!entry.unlocks.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("caa.research.ui.unlocks"), x,
                yOff + layout.unlocksLabelY, 0xFFB5B5B5, false);

            for (int i = 0; i < entry.unlocks.size(); i++) {
                int column = i % layout.unlockColumns;
                int row = i / layout.unlockColumns;
                int cellX = x + column * (layout.unlockCell + layout.unlockGap);
                int cellY = yOff + layout.unlocksTop + row * (layout.unlockCell + layout.unlockGap);
                UnlockEntry unlock = entry.unlocks.get(i);

                Rect cellRect = new Rect(cellX, cellY, layout.unlockCell, layout.unlockCell);
                renderIcon(graphics, unlock.icon, cellRect.cx(), cellRect.cy(), 1.0F);
                if (hoverArea && cellRect.contains(mouseX, mouseY)) {
                    this.hoveredUnlockEntry = unlock;
                    drawHoverHighlight(graphics, cellRect);
                }
            }

        }

        if (entry.hasDesc) {
            List<FormattedCharSequence> lines = this.font.split(entry.desc, width);
            for (int i = 0; i < lines.size(); i++)
                graphics.drawString(this.font, lines.get(i), x, yOff + layout.descTop + i * 10, 0xFFCCCCCC, false);
        }

        graphics.disableScissor();

        if (layout.height > viewHeight)
            drawVScrollbar(graphics, new Rect(detailsRect.right() - 4, detailsRect.y() + HEADER_H, 3,
                viewBottom - (detailsRect.y() + HEADER_H)), viewHeight, layout.height, detailsScroll);

        if (!entry.recipe.special)
            drawDetailButtons(graphics, state, entry, mouseX, mouseY);
    }

    private String formatDuration(int submitted, int total) {
        boolean minutes = total >= 20000;
        boolean seconds = !minutes && total >= 20;
        String unit = Component.translatable(
            minutes ? "caa.unit.min" : seconds ? "caa.unit.sec" : "caa.unit.tick").getString();
        if (submitted > 0)
            return durationValue(submitted, seconds, minutes) + "/" + durationValue(total, seconds, minutes) + " " + unit;
        return durationValue(total, seconds, minutes) + " " + unit;
    }

    private static String durationValue(int ticks, boolean seconds, boolean minutes) {
        DecimalFormat df = new DecimalFormat("0.#");
        if (minutes)
            return df.format(ticks / 1200.0F);
        if (seconds)
            return df.format(ticks / 20.0F);
        return Integer.toString(ticks);
    }

    private boolean isInDetailsView(double mouseX, double mouseY, int viewTop, int viewBottom) {
        return mouseX >= detailsRect.x() && mouseX < detailsRect.right()
            && mouseY >= viewTop && mouseY < viewBottom;
    }

    private void drawDetailButtons(GuiGraphics graphics, Util.State state, TechEntry entry, int mouseX, int mouseY) {
        Rect start = startButton();
        Rect unresearch = unresearchButton();
        boolean canAdd = canAddToQueue(entry, state);
        boolean canRemove = Util.isQueued(level, entry.id);

        drawButton(graphics, start, Component.translatable("caa.research.ui.start"),
            start.contains(mouseX, mouseY), canAdd);
        drawButton(graphics, unresearch, Component.translatable("caa.research.ui.unresearch"),
            unresearch.contains(mouseX, mouseY), canRemove);
    }

    private boolean canAddToQueue(TechEntry entry, Util.State state) {
        if (entry.recipe.special || state != Util.State.AVAILABLE)
            return false;
        if (Util.isQueued(level, entry.id))
            return false;
        return Util.getQueue(level).size() < PlayerResearchData.QUEUE_MAX_SIZE;
    }

    private void drawButton(GuiGraphics graphics, Rect rect, Component label, boolean hovered, boolean enabled) {
        int body = !enabled ? 0xFF333333 : hovered ? 0xFF5E5E5E : 0xFF474747;
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), enabled ? 0xFF121212 : 0xFF1A1A1A);
        graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1, rect.bottom() - 1, body);
        if (enabled)
            graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1, rect.y() + 2, 0xFF737373);
        String text = this.font.plainSubstrByWidth(label.getString(), Math.max(0, rect.w() - 6));
        int color = enabled ? 0xFFF0F0F0 : 0xFF808080;
        graphics.drawString(this.font, text, rect.cx() - this.font.width(text) / 2, rect.y() + 4, color, false);
    }

    // ---------------------------------------------------------------------------------------------
    // Technology list

    private void drawList(GuiGraphics graphics, int mouseX, int mouseY) {
        drawPanel(graphics, listRect, null);
        graphics.drawString(this.font, Component.translatable("caa.research.ui.list"),
            listRect.x() + 6, listRect.y() + 5, 0xFFF0F0F0, false);

        Rect inner = listInner();
        if (inner.w() <= 0 || inner.h() <= 0)
            return;

        List<TechEntry> list = displayEntries();
        int columns = listColumns(inner);
        int rows = (list.size() + columns - 1) / columns;
        int contentHeight = rows * (LIST_CELL + LIST_GAP) + 2;
        this.listScroll = Mth.clamp(this.listScroll, 0, Math.max(0, contentHeight - inner.h() + 2));

        graphics.enableScissor(inner.x(), inner.y(), inner.right(), inner.bottom());
        for (int i = 0; i < list.size(); i++) {
            int column = i % columns;
            int row = i / columns;
            int x = inner.x() + 4 + column * (LIST_CELL + LIST_GAP);
            int y = inner.y() + 2 + row * (LIST_CELL + LIST_GAP) - listScroll;
            if (y + LIST_CELL < inner.y() || y > inner.bottom())
                continue;
            TechEntry entry = list.get(i);
            Rect cell = new Rect(x, y, LIST_CELL, LIST_CELL);
            drawListCell(graphics, entry, cell, entry.id.equals(selected), cell.contains(mouseX, mouseY));
        }
        graphics.disableScissor();

        if (contentHeight > inner.h())
            drawVScrollbar(graphics, listScrollRect(),
                inner.h(), contentHeight, listScroll);

        if (list.isEmpty())
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.empty"),
                inner.cx(), inner.cy() - 4, 0xFF9C9C9C);
    }

    private void drawListCell(
        GuiGraphics graphics, TechEntry entry, Rect cell, boolean selected, boolean hovered
    ) {
        Util.State state = Util.getState(level, entry.node);
        float progress = Util.getProgressFraction(level, entry.id);
        // Keep showing partial progress even after the research left the queue (canceled).
        boolean showProgress = progress > 0.0F && progress < 1.0F;
        int barHeight = 4;

        int border = selected ? COL_SELECTED : hovered ? 0xFFBDBDBD : 0xFF1A1A1A;
        graphics.fill(cell.x(), cell.y(), cell.right(), cell.bottom(), border);
        graphics.fill(cell.x() + 1, cell.y() + 1,
            cell.right() - 1, cell.bottom() - 1, stateBody(state));
        graphics.fill(cell.x() + 1, cell.bottom() - barHeight,
            cell.right() - 1, cell.bottom() - 1, stateBar(state));
        if (showProgress) {
            int filled = Math.max(0, Math.round((cell.w() - 2) * progress));
            graphics.fill(cell.x() + 1, cell.bottom() - barHeight,
                cell.x() + 1 + filled, cell.bottom() - 1, 0xFFFFE27A);
        }

        int iconCenterY = cell.y() + (cell.h() - barHeight) / 2 + 1;
        renderIcon(graphics, entry.icon, cell.cx(), iconCenterY, 0.95F);
    }

    // ---------------------------------------------------------------------------------------------
    // Technology tree (top-down: parents above, children below)

    private static final class RenderTree {
        final Map<TechTreeLayout.Node, Rect> rects = new IdentityHashMap<>();
        final List<TreeEdge> edges = new ArrayList<>();
        int contentW;
        int contentH;
    }

    private record TreeEdge(int parentX, int parentBottomY, int childX, int childEndY, int busY,
                            boolean arrow, @Nullable ResourceLocation fromId, @Nullable ResourceLocation toId) {}

    private void ensureRenderTree() {
        TechEntry entry = selectedEntry();
        TechTreeLayout layout = entry == null ? null : TechTreeLayout.getTreeByTechNode(entry.node);
        if (layout == null) {
            cachedTreeLayout = null;
            renderTree = null;
            return;
        }
        if (layout == cachedTreeLayout && renderTree != null)
            return;
        cachedTreeLayout = layout;
        renderTree = buildRenderTree(layout);
    }

    /**
     * Turns TechTreeLayout's layered DAG (including its invisible dummy nodes) into drawable node
     * rectangles and edge routes. Real cards and dummy slots are laid out with their own widths
     * (a dummy is narrow and the gaps beside it are halved). The widest layer defines the content
     * width and keeps its natural layout; every other layer slides its nodes towards the mean of
     * their parents (downwards) or children (upwards).
     * Edges from the same parent, and edges pointing to the same child, share one horizontal
     * segment height per layer gap. Edges into a dummy are drawn to the dummy's bottom edge
     * without an arrow, so consecutive segments form one continuous path through the dummy slots.
     */
    private RenderTree buildRenderTree(TechTreeLayout layout) {
        RenderTree result = new RenderTree();
        List<List<TechTreeLayout.Node>> layers = layout.layers;
        if (layers.isEmpty())
            return result;

        int layerCount = layers.size();
        int[] layerWidth = new int[layerCount];
        Map<TechTreeLayout.Node, Integer> widths = new IdentityHashMap<>();
        Map<TechTreeLayout.Node, Double> naturalCenter = new IdentityHashMap<>();
        int widestLayer = 0;
        for (int r = 0; r < layerCount; r++) {
            List<TechTreeLayout.Node> layer = layers.get(r);
            int cursor = 0;
            for (int i = 0; i < layer.size(); i++) {
                TechTreeLayout.Node node = layer.get(i);
                int w = treeNodeWidth(node);
                widths.put(node, w);
                naturalCenter.put(node, cursor + w / 2.0);
                cursor += w;
                if (i + 1 < layer.size())
                    cursor += treeNodeGap(node, layer.get(i + 1));
            }
            layerWidth[r] = cursor;
            if (cursor > layerWidth[widestLayer])
                widestLayer = r;
        }
        int contentWidth = layerWidth[widestLayer];
        // Sliding layers may overhang the widest layer by a few pixels on either side.
        result.contentW = contentWidth + TREE_SLIDE_MARGIN * 2;

        Map<TechTreeLayout.Node, Double> centerXd = new IdentityHashMap<>();
        for (List<TechTreeLayout.Node> layer : layers) {
            for (TechTreeLayout.Node node : layer)
                centerXd.put(node, naturalCenter.get(node) + (contentWidth - layerWidth[node.rank]) / 2.0);
        }
        // The widest layer anchors the content width and stays at its natural positions.
        for (TechTreeLayout.Node node : layers.get(widestLayer))
            centerXd.put(node, naturalCenter.get(node));

        // From the widest layer downwards: each node slides as close as possible to the mean of
        // its parents' horizontal positions.
        for (int r = widestLayer + 1; r < layerCount; r++) {
            Map<TechTreeLayout.Node, Double> desired = new IdentityHashMap<>();
            List<TechTreeLayout.Node> referenceLayer = layers.get(r - 1);
            for (TechTreeLayout.Node node : layers.get(r)) {
                double sum = 0;
                int count = 0;
                for (TechTreeLayout.Node parent : node.parents) {
                    Double x = centerXd.get(parent);
                    if (x != null) {
                        sum += x;
                        count++;
                    }
                }
                double target = count == 0 ? centerXd.get(node) : sum / count;
                if (count > 0)
                    target = snapToLayer(referenceLayer, centerXd, target);
                desired.put(node, target);
            }
            positionTreeLayer(layers.get(r), desired, centerXd, contentWidth, widths);
        }

        // From the widest layer upwards: each node slides as close as possible to the mean of
        // its children's horizontal positions.
        for (int r = widestLayer - 1; r >= 0; r--) {
            Map<TechTreeLayout.Node, Double> desired = new IdentityHashMap<>();
            List<TechTreeLayout.Node> referenceLayer = layers.get(r + 1);
            for (TechTreeLayout.Node node : layers.get(r)) {
                double sum = 0;
                int count = 0;
                for (TechTreeLayout.Node child : node.children) {
                    Double x = centerXd.get(child);
                    if (x != null) {
                        sum += x;
                        count++;
                    }
                }
                double target = count == 0 ? centerXd.get(node) : sum / count;
                if (count > 0)
                    target = snapToLayer(referenceLayer, centerXd, target);
                desired.put(node, target);
            }
            positionTreeLayer(layers.get(r), desired, centerXd, contentWidth, widths);
        }

        Map<TechTreeLayout.Node, Integer> centerX = new IdentityHashMap<>();
        for (List<TechTreeLayout.Node> layer : layers) {
            for (TechTreeLayout.Node node : layer) {
                int w = widths.get(node);
                int center = (int) Math.round(centerXd.get(node));
                center = Mth.clamp(center,
                    w / 2 - TREE_SLIDE_MARGIN, contentWidth - w / 2 + TREE_SLIDE_MARGIN);
                centerX.put(node, center + TREE_SLIDE_MARGIN);
            }
        }

        // Per layer gap, union the endpoints of each edge so that edges sharing a parent or a
        // child (transitively) also share the same horizontal segment height.
        List<Map<TechTreeLayout.Node, Integer>> gapComponentIndex = new ArrayList<>();
        int[] componentCount = new int[Math.max(0, layerCount - 1)];
        for (int r = 0; r < layerCount - 1; r++) {
            Map<TechTreeLayout.Node, TechTreeLayout.Node> unionFind = new IdentityHashMap<>();
            Set<TechTreeLayout.Node> participants = Collections.newSetFromMap(new IdentityHashMap<>());
            for (TechTreeLayout.Node parent : layers.get(r)) {
                for (TechTreeLayout.Node child : parent.children) {
                    if (child.rank != r + 1)
                        continue;
                    union(unionFind, parent, child);
                    participants.add(parent);
                    participants.add(child);
                }
            }

            Map<TechTreeLayout.Node, Integer> repMinX = new IdentityHashMap<>();
            Set<TechTreeLayout.Node> representatives = Collections.newSetFromMap(new IdentityHashMap<>());
            for (TechTreeLayout.Node node : participants) {
                TechTreeLayout.Node rep = find(unionFind, node);
                representatives.add(rep);
                int cx = centerX.get(node);
                Integer previous = repMinX.get(rep);
                if (previous == null || cx < previous)
                    repMinX.put(rep, cx);
            }

            List<TechTreeLayout.Node> orderedReps = new ArrayList<>(representatives);
            orderedReps.sort(Comparator.comparingInt(repMinX::get));
            Map<TechTreeLayout.Node, Integer> repIndex = new IdentityHashMap<>();
            for (int i = 0; i < orderedReps.size(); i++)
                repIndex.put(orderedReps.get(i), i);

            Map<TechTreeLayout.Node, Integer> componentIndex = new IdentityHashMap<>();
            for (TechTreeLayout.Node node : participants)
                componentIndex.put(node, repIndex.get(find(unionFind, node)));
            gapComponentIndex.add(componentIndex);
            componentCount[r] = orderedReps.size();
        }

        int[] layerY = new int[layerCount];
        layerY[0] = 0;
        for (int r = 0; r < layerCount - 1; r++) {
            int count = componentCount[r];
            int gap = TREE_V_GAP;
            if (count > 0)
                gap = Math.max(gap, TREE_BUS_PAD * 2 + count * TREE_BUS_STEP);
            layerY[r + 1] = layerY[r] + TREE_NODE_HEIGHT + gap;
        }
        result.contentH = layerY[layerCount - 1] + TREE_NODE_HEIGHT;

        Map<TechTreeLayout.Node, Integer> busY = new IdentityHashMap<>();
        for (int r = 0; r < layerCount - 1; r++) {
            Map<TechTreeLayout.Node, Integer> componentIndex = gapComponentIndex.get(r);
            int firstBusY = layerY[r] + TREE_NODE_HEIGHT + TREE_BUS_PAD;
            for (TechTreeLayout.Node parent : layers.get(r)) {
                Integer index = componentIndex.get(parent);
                if (index != null)
                    busY.put(parent, firstBusY + index * TREE_BUS_STEP);
            }
        }

        for (List<TechTreeLayout.Node> layer : layers) {
            for (TechTreeLayout.Node node : layer) {
                if (!node.isVirtual())
                    result.rects.put(node, new Rect(
                        centerX.get(node) - TREE_NODE_WIDTH / 2,
                        layerY[node.rank], TREE_NODE_WIDTH, TREE_NODE_HEIGHT));
            }
        }

        for (int r = 0; r < layerCount - 1; r++) {
            for (TechTreeLayout.Node parent : layers.get(r)) {
                Integer bus = busY.get(parent);
                if (bus == null)
                    continue;
                int parentX = centerX.get(parent);
                int parentBottomY = layerY[r] + TREE_NODE_HEIGHT;
                TechTreeLayout.Node realParent = parent.isVirtual() ? chainRealParent(parent) : parent;
                for (TechTreeLayout.Node child : parent.children) {
                    if (child.rank != r + 1)
                        continue;
                    int childX = centerX.get(child);
                    boolean virtualChild = child.isVirtual();
                    // A segment into a dummy runs to its bottom edge; the next layer's segment
                    // starts at the same point, forming one continuous multi-bend path.
                    int childEndY = layerY[child.rank] + (virtualChild ? TREE_NODE_HEIGHT : 0);
                    TechTreeLayout.Node realChild = virtualChild ? chainRealChild(child) : child;
                    result.edges.add(new TreeEdge(parentX, parentBottomY, childX, childEndY, bus,
                        !virtualChild, realId(realParent), realId(realChild)));
                }
            }
        }
        return result;
    }

    private static int treeNodeWidth(TechTreeLayout.Node node) {
        return node.isVirtual() ? TREE_VIRTUAL_WIDTH : TREE_NODE_WIDTH;
    }

    private static int treeNodeGap(TechTreeLayout.Node a, TechTreeLayout.Node b) {
        return (a.isVirtual() || b.isVirtual()) ? TREE_H_GAP / 2 : TREE_H_GAP;
    }

    /**
     * If the target position is close enough to an existing real card in the reference layer,
     * snap to that card's exact center so the connecting edge stays straight.
     */
    private static double snapToLayer(List<TechTreeLayout.Node> referenceLayer,
                                      Map<TechTreeLayout.Node, Double> centerXd,
                                      double target) {
        double best = target;
        double bestDistance = TREE_SNAP_DISTANCE;
        for (TechTreeLayout.Node other : referenceLayer) {
            if (other.isVirtual())
                continue;
            Double x = centerXd.get(other);
            if (x == null)
                continue;
            double distance = Math.abs(x - target);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = x;
            }
        }
        return best;
    }

    /**
     * Places a layer's nodes as close as possible to their desired x without overlapping.
     * A forward pass pushes nodes right past their left neighbour; a backward pass pulls nodes
     * back from the right limit only where necessary, so nodes already at their desired position
     * (for example, one aligned with its single parent) are not shifted by overflow elsewhere.
     */
    private static void positionTreeLayer(List<TechTreeLayout.Node> layer,
                                          Map<TechTreeLayout.Node, Double> desired,
                                          Map<TechTreeLayout.Node, Double> centerXd,
                                          int contentWidth,
                                          Map<TechTreeLayout.Node, Integer> widths) {
        if (layer.isEmpty())
            return;
        int size = layer.size();
        double[] placed = new double[size];
        double minLeft = -TREE_SLIDE_MARGIN;
        double maxRight = contentWidth + TREE_SLIDE_MARGIN;

        // Forward pass: respect the desired center, but never overlap the previous node.
        for (int i = 0; i < size; i++) {
            TechTreeLayout.Node node = layer.get(i);
            double w = widths.get(node);
            double minCenter;
            if (i == 0) {
                minCenter = minLeft + w / 2.0;
            } else {
                TechTreeLayout.Node prev = layer.get(i - 1);
                minCenter = placed[i - 1] + widths.get(prev) / 2.0
                    + treeNodeGap(prev, node) + w / 2.0;
            }
            placed[i] = Math.max(desired.get(node), minCenter);
        }

        // Backward pass: pull back the right side only as much as needed to stay in bounds.
        TechTreeLayout.Node last = layer.get(size - 1);
        double maxLastCenter = maxRight - widths.get(last) / 2.0;
        if (placed[size - 1] > maxLastCenter)
            placed[size - 1] = maxLastCenter;
        for (int i = size - 2; i >= 0; i--) {
            TechTreeLayout.Node node = layer.get(i);
            TechTreeLayout.Node next = layer.get(i + 1);
            double maxCenter = placed[i + 1] - widths.get(next) / 2.0
                - treeNodeGap(node, next) - widths.get(node) / 2.0;
            if (placed[i] > maxCenter)
                placed[i] = maxCenter;
        }

        // The row always fits in [minLeft, maxRight], but guard against rounding surprises.
        TechTreeLayout.Node first = layer.get(0);
        double minFirstCenter = minLeft + widths.get(first) / 2.0;
        if (placed[0] < minFirstCenter) {
            double shift = minFirstCenter - placed[0];
            for (int i = 0; i < size; i++)
                placed[i] += shift;
        }

        for (int i = 0; i < size; i++)
            centerXd.put(layer.get(i), placed[i]);
    }

    private static TechTreeLayout.Node find(Map<TechTreeLayout.Node, TechTreeLayout.Node> unionFind,
                                            TechTreeLayout.Node node) {        TechTreeLayout.Node parent = unionFind.get(node);
        if (parent == null) {
            unionFind.put(node, node);
            return node;
        }
        if (parent == node)
            return node;
        TechTreeLayout.Node root = find(unionFind, parent);
        unionFind.put(node, root);
        return root;
    }

    private static void union(Map<TechTreeLayout.Node, TechTreeLayout.Node> unionFind,
                              TechTreeLayout.Node a, TechTreeLayout.Node b) {
        TechTreeLayout.Node rootA = find(unionFind, a);
        TechTreeLayout.Node rootB = find(unionFind, b);
        if (rootA != rootB)
            unionFind.put(rootA, rootB);
    }

    @Nullable
    private static TechTreeLayout.Node chainRealParent(TechTreeLayout.Node dummy) {
        TechTreeLayout.Node current = dummy;
        while (current.isVirtual() && current.parents.size() == 1) {
            TechTreeLayout.Node parent = current.parents.get(0);
            if (!parent.isVirtual())
                return parent;
            current = parent;
        }
        return null;
    }

    @Nullable
    private static TechTreeLayout.Node chainRealChild(TechTreeLayout.Node dummy) {
        TechTreeLayout.Node current = dummy;
        while (current.isVirtual() && current.children.size() == 1) {
            TechTreeLayout.Node child = current.children.get(0);
            if (!child.isVirtual())
                return child;
            current = child;
        }
        return null;
    }

    @Nullable
    private static ResourceLocation realId(@Nullable TechTreeLayout.Node node) {
        return node == null || node.isVirtual() || node.inner == null || node.inner.recipe == null
            ? null : node.inner.recipe.id;
    }

    private int treeOriginX() {
        return treeInner().x() + treeScrollX;
    }

    private int treeOriginY() {
        return treeInner().y() + treeScrollY;
    }

    private void clampTreePan() {
        Rect inner = treeInner();
        if (renderTree == null) {
            treeScrollX = 0;
            treeScrollY = 0;
            return;
        }
        if (renderTree.contentW <= inner.w())
            treeScrollX = (inner.w() - renderTree.contentW) / 2;
        else
            treeScrollX = Mth.clamp(treeScrollX,
                inner.w() / 2 - renderTree.contentW + TREE_NODE_WIDTH / 2,
                inner.w() / 2 - TREE_NODE_WIDTH / 2);
        if (renderTree.contentH <= inner.h())
            treeScrollY = (inner.h() - renderTree.contentH) / 2;
        else
            treeScrollY = Mth.clamp(treeScrollY,
                inner.h() / 2 - renderTree.contentH + TREE_NODE_HEIGHT / 2,
                inner.h() / 2 - TREE_NODE_HEIGHT / 2);
    }

    private void centerOnSelected() {
        ensureRenderTree();
        TechEntry entry = selectedEntry();
        if (entry == null || renderTree == null)
            return;
        TechTreeLayout.Node node = TechTreeLayout.getViewNodeByTechNode(entry.node);
        Rect rect = node == null ? null : renderTree.rects.get(node);
        if (rect == null)
            return;
        Rect inner = treeInner();
        treeScrollX = inner.w() / 2 - (rect.x() + rect.w() / 2);
        treeScrollY = inner.h() / 2 - (rect.y() + rect.h() / 2);
        clampTreePan();
    }

    private void selectAndCenter(ResourceLocation id) {
        select(id);
        centerOnSelected();
    }

    private void drawTree(GuiGraphics graphics, int mouseX, int mouseY) {
        drawPanel(graphics, treeRect, Component.translatable("caa.research.ui.tree"));

        Rect close = closeButtonRect();
        boolean closeHovered = close.contains(mouseX, mouseY);
        graphics.fill(close.x(), close.y(), close.right(), close.bottom(),
            closeHovered ? 0xFF6A4A4A : 0xFF3A3A3A);
        drawCross(graphics, close.x() + 3, close.y() + 3, Math.max(3, close.w() - 6),
            closeHovered ? 0xFFFFD0D0 : 0xFFD0D0D0);

        Rect inner = treeInner();
        if (inner.w() <= 0 || inner.h() <= 0)
            return;

        graphics.fill(inner.x(), inner.y(), inner.right(), inner.bottom(), COL_TREE_BG);
        for (int x = inner.x(); x < inner.right(); x += 32)
            graphics.fill(x, inner.y(), x + 1, inner.bottom(), 0x0AFFFFFF);
        for (int y = inner.y(); y < inner.bottom(); y += 32)
            graphics.fill(inner.x(), y, inner.right(), y + 1, 0x0AFFFFFF);

        ensureRenderTree();
        if (renderTree == null) {
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.select"),
                inner.cx(), inner.cy() - 4, 0xFF9C9C9C);
            return;
        }

        clampTreePan();
        int originX = treeOriginX();
        int originY = treeOriginY();

        graphics.enableScissor(inner.x(), inner.y(), inner.right(), inner.bottom());

        for (TreeEdge edge : renderTree.edges) {
            if (!isSelectedEdge(edge.fromId(), edge.toId()))
                drawTreeEdge(graphics, edge, originX, originY, COL_CONNECTOR);
        }
        for (TreeEdge edge : renderTree.edges) {
            if (isSelectedEdge(edge.fromId(), edge.toId()))
                drawTreeEdge(graphics, edge, originX, originY, COL_SELECTED);
        }

        for (Map.Entry<TechTreeLayout.Node, Rect> entry : renderTree.rects.entrySet()) {
            Rect rect = entry.getValue();
            int x = originX + rect.x();
            int y = originY + rect.y();
            if (x + rect.w() < inner.x() || x > inner.right() || y + rect.h() < inner.y() || y > inner.bottom())
                continue;
            TechEntry techEntry = byId.get(entry.getKey().inner.recipe.id);
            if (techEntry == null)
                continue;
            Rect screen = new Rect(x, y, rect.w(), rect.h());
            drawNodeCard(graphics, techEntry, screen, screen.contains(mouseX, mouseY));
        }

        graphics.disableScissor();
    }

    private boolean isSelectedEdge(@Nullable ResourceLocation fromId, @Nullable ResourceLocation toId) {
        return selected != null && (selected.equals(fromId) || selected.equals(toId));
    }

    private void drawTreeEdge(GuiGraphics graphics, TreeEdge edge, int originX, int originY, int color) {
        int parentX = originX + edge.parentX();
        int parentBottomY = originY + edge.parentBottomY();
        int childX = originX + edge.childX();
        int childEndY = originY + edge.childEndY();
        int busY = originY + edge.busY();

        graphics.fill(parentX, parentBottomY, parentX + 1, busY, color);
        int left = Math.min(parentX, childX);
        int right = Math.max(parentX, childX);
        graphics.fill(left, busY, right + 1, busY + 1, color);

        if (edge.arrow()) {
            int tipY = childEndY - 2;
            graphics.fill(childX, busY, childX + 1, tipY - 3, color);
            graphics.fill(childX - 2, tipY - 3, childX + 3, tipY - 2, color);
            graphics.fill(childX - 1, tipY - 2, childX + 2, tipY - 1, color);
            graphics.fill(childX, tipY - 1, childX + 1, tipY, color);
        } else {
            graphics.fill(childX, busY, childX + 1, childEndY, color);
        }
    }

    private void drawNodeCard(GuiGraphics graphics, TechEntry entry, Rect rect, boolean hovered) {
        Util.State state = Util.getState(level, entry.node);
        boolean selectedNode = entry.id.equals(selected);
        int border = selectedNode ? COL_SELECTED : hovered ? 0xFFE8E8E8 : 0xFF121212;
        int squareBottom = rect.y() + TREE_NODE_WIDTH;

        graphics.fill(rect.x() - 1, rect.y() - 1, rect.right() + 1, rect.bottom() + 1, border);
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), stateBody(state));
        graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1, squareBottom, stateHead(state));
        graphics.fill(rect.x() + 1, squareBottom, rect.right() - 1, rect.bottom() - 1, stateBar(state));

        // 36x36 square: 1.5x main icon, centred.
        renderIcon(graphics, entry.icon, rect.cx(), rect.y() + TREE_NODE_WIDTH / 2, 1.5F);

        // 36x8 strip below: up to five material icons, left-aligned with 1px gaps.
        int mini = 6;
        int count = Math.min(5, entry.costs.size());
        int iconY = squareBottom + TREE_NODE_BAR / 2;
        int iconX = rect.x() + 2;
        for (int i = 0; i < count; i++) {
            Icon costIcon = entry.costs.get(i).icon;
            renderIcon(graphics, costIcon, iconX + mini / 2, iconY, mini / 16.0F);
            iconX += mini + 1;
        }
    }

    private void drawVScrollbar(GuiGraphics graphics, Rect track, int viewportHeight, int contentHeight, int scroll) {
        graphics.fill(track.x(), track.y(), track.right(), track.bottom(), 0xFF1A1A1A);
        int trackHeight = track.h();
        int thumbHeight = Math.max(10, (int) ((long) trackHeight * viewportHeight / Math.max(1, contentHeight)));
        int maxScroll = Math.max(1, contentHeight - viewportHeight);
        int clampedScroll = Mth.clamp(scroll, 0, maxScroll);
        int thumbY = track.y() + (int) ((long) (trackHeight - thumbHeight) * clampedScroll / maxScroll);
        graphics.fill(track.x(), thumbY, track.right(), thumbY + thumbHeight, 0xFF6E6E6E);
    }

    private void drawCross(GuiGraphics graphics, int x, int y, int size, int color) {
        for (int i = 0; i < size; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            graphics.fill(x + size - 1 - i, y + i, x + size - i, y + i + 1, color);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Icon rendering

    private void renderIcon(GuiGraphics graphics, Icon icon, int cx, int cy, float scale) {
        if (icon.isEmpty())
            return;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(cx, cy, 150);
        pose.scale(scale, scale, scale);
        if (icon.isFluid)
            renderFluid(graphics, icon.getFluid());
        else
            renderItemStack(graphics, icon.getItem());
        pose.popPose();

        if (!icon.corner.isEmpty()) {
            pose.pushPose();
            pose.translate(cx, cy, 200);
            pose.scale(scale, scale, scale);
            pose.translate(3, 3, 0);
            pose.scale(.5f, .5f, .5f);
            if (icon.corner.isFluid)
                renderFluid(graphics, icon.corner.getFluid());
            else
                renderItemStack(graphics, icon.corner.getItem());
            pose.popPose();
        }
    }

    private void renderItemStack(GuiGraphics graphics, ItemStack stack) {
        if (stack.isEmpty())
            return;
        ItemRenderer renderer = Minecraft.getInstance().getItemRenderer();
        BakedModel model = renderer.getModel(stack, level, null, 0);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.mulPoseMatrix((new Matrix4f()).scaling(16, -16, 16));
        boolean blockLight = !model.usesBlockLight();
        if (blockLight) {
            Lighting.setupForFlatItems();
        }
        renderer.render(stack, ItemDisplayContext.GUI, false, pose, graphics.bufferSource(),
            LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, model);
        graphics.flush();
        if (blockLight) {
            Lighting.setupFor3DItems();
        }
        pose.popPose();
    }

    private void renderFluid(GuiGraphics graphics, FluidStack fluid) {
        if (fluid.isEmpty())
            return;
        IClientFluidTypeExtensions props = IClientFluidTypeExtensions.of(fluid.getFluid());
        ResourceLocation stillTexture = props.getStillTexture(fluid);
        if (stillTexture == null)
            return;
        TextureAtlasSprite sprite = Minecraft.getInstance()
            .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
            .apply(stillTexture);
        int color = props.getTintColor(fluid);

        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderTypes.getGlowingTranslucent());

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(-8, 8, 0);
        pose.scale(16, -16, 16);
        FluidRenderer.renderTiledFace(Direction.SOUTH, 0, 0, 1, 1, 0,
            buffer, pose, LightTexture.FULL_BRIGHT, color, sprite, 1);
        pose.popPose();
        graphics.flush();
    }

    /**
     * Vanilla-style white hover highlight. Drawn at a z above item icons (z = 150) and fluid icons
     * (z = 100) so the highlight is not hidden behind them.
     */
    private void drawHoverHighlight(GuiGraphics graphics, Rect rect) {
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), 200, 0x40FFFFFF);
    }

    private void drawHoverTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredUnlockEntry != null && this.hoveredUnlockEntry.title.getString().isEmpty()) {
            this.hoveredIcon = this.hoveredUnlockEntry.icon;
        }
        if (this.hoveredIcon != null) {
            if (this.hoveredIcon.isFluid) {
                FluidStack fluid = this.hoveredIcon.getFluid();
                List<Component> lines = new ArrayList<>();
                lines.add(fluid.getDisplayName());
                ResourceLocation fluidId = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
                if (fluidId != null) {
                    if (Minecraft.getInstance().options.advancedItemTooltips)
                        lines.add(Component.literal(fluidId.toString()).withStyle(ChatFormatting.DARK_GRAY));
                    addModName(lines, fluidId.getNamespace());
                }
                graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            } else {
                graphics.renderTooltip(this.font, this.hoveredIcon.getItem(), mouseX, mouseY);
            }
            return;
        }

        if (this.hoveredQueueEntry != null) {
            drawTechTooltip(graphics, this.hoveredQueueEntry, mouseX, mouseY);
            return;
        }

        if (this.hoveredUnlockEntry != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(this.hoveredUnlockEntry.title);
            addModName(lines, this.hoveredUnlockEntry.recipe.getId().getNamespace());
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }

        TechEntry entry = nodeAt(mouseX, mouseY);
        if (entry == null)
            entry = listEntryAt(mouseX, mouseY);
        if (entry != null)
            drawTechTooltip(graphics, entry, mouseX, mouseY);
    }

    private void addModName(List<Component> lines, String namespace) {
        ModList.get().getModContainerById(namespace).ifPresent(container ->
            lines.add(Component.literal(container.getModInfo().getDisplayName())
                .withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC)));
    }

    private void drawTechTooltip(GuiGraphics graphics, TechEntry entry, int mouseX, int mouseY) {
        Util.State state = Util.getState(level, entry.node);
        List<Component> lines = new ArrayList<>();
        lines.add(entry.title.copy().withStyle(ChatFormatting.GOLD));
        lines.add(Util.stateLabel(state).copy().withStyle(switch (state) {
            case RESEARCHED -> ChatFormatting.GREEN;
            case AVAILABLE, IN_PROGRESS -> ChatFormatting.GOLD;
            default -> ChatFormatting.GRAY;
        }));
        if (entry.hasDesc) {
            String remaining = entry.desc.getString();
            while (!remaining.isEmpty() && lines.size() < 8) {
                String line = this.font.plainSubstrByWidth(remaining, 190);
                if (line.isEmpty())
                    break;
                lines.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
                remaining = remaining.substring(line.length()).trim();
            }
        }
        graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
    }

    // ---------------------------------------------------------------------------------------------
    // Interaction

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button))
            return true;
        if (button != 0)
            return false;

        if (closeButtonRect().contains(mouseX, mouseY)) {
            onClose();
            return true;
        }

        TechEntry queued = queueEntryAt(mouseX, mouseY);
        if (queued != null) {
            selectAndCenter(queued.id);
            return true;
        }

        TechEntry node = nodeAt(mouseX, mouseY);
        if (node != null) {
            select(node.id);
            return true;
        }

        if (treeInner().contains(mouseX, mouseY)) {
            draggingTree = true;
            treeDragStartX = mouseX;
            treeDragStartY = mouseY;
            treeDragStartPanX = treeScrollX;
            treeDragStartPanY = treeScrollY;
            return true;
        }

        TechEntry listEntry = listEntryAt(mouseX, mouseY);
        if (listEntry != null) {
            selectAndCenter(listEntry.id);
            return true;
        }

        TechEntry entry = selectedEntry();
        if (entry != null && !entry.recipe.special) {
            if (startButton().contains(mouseX, mouseY)) {
                Util.State state = Util.getState(level, entry.node);
                Player player = Minecraft.getInstance().player;
                if (player != null && canAddToQueue(entry, state)) {
                    playButtonClick();
                    ResearchData.sendResearchQueueAdd(level, player.getUUID(), entry.id);
                }
                return true;
            }
            if (unresearchButton().contains(mouseX, mouseY)) {
                Player player = Minecraft.getInstance().player;
                if (player != null && Util.isQueued(level, entry.id)) {
                    playButtonClick();
                    ResearchData.sendResearchQueueRemove(level, player.getUUID(), entry.id);
                }
                return true;
            }
        }

        return handleDetailsIconClick(mouseX, mouseY);
    }

    // ---------------------------------------------------------------------------------------------
    // JEI integration

    private void openIngredient(Icon icon) {
        if (icon == null || icon.isEmpty())
            return;
        if (icon.isFluid)
            CAAJEI.showRecipesForFluid(icon.getFluid());
        else
            CAAJEI.showRecipesForItem(icon.getItem());
    }

    private void openUnlock(UnlockEntry unlock) {
        if (unlock.recipe != null)
            CAAJEI.showRecipe(unlock.recipe, level == null ? null : level.registryAccess());
        else
            openIngredient(unlock.icon);
    }

    /**
     * Handles clicks on the cost icons (show recipes for the ingredient, like JEI's R key) and on
     * the unlock icons (open the exact recipe, like clicking a JEI bookmark).
     */
    private boolean handleDetailsIconClick(double mouseX, double mouseY) {
        TechEntry entry = selectedEntry();
        if (entry == null || !CAAJEI.isAvailable())
            return false;

        int viewTop = detailsRect.y() + HEADER_H + 2;
        int viewBottom = detailsRect.bottom() - 20;
        if (!isInDetailsView(mouseX, mouseY, viewTop, viewBottom))
            return false;

        int x = detailsRect.x() + 6;
        int width = Math.max(20, detailsRect.w() - 12);
        DetailsLayout layout = layoutDetails(entry, width);
        int yOff = viewTop - detailsScroll;

        for (CostCell cell : layout.costCells) {
            Rect iconRect = new Rect(x + cell.x(), yOff + cell.y(), 16, 16);
            if (iconRect.contains(mouseX, mouseY)) {
                Icon icon = cell.entry().icon;
                if (!icon.isEmpty())
                    openIngredient(icon);
                return true;
            }
        }

        for (int i = 0; i < entry.unlocks.size(); i++) {
            int column = i % layout.unlockColumns;
            int row = i / layout.unlockColumns;
            Rect cellRect = new Rect(
                x + column * (layout.unlockCell + layout.unlockGap),
                yOff + layout.unlocksTop + row * (layout.unlockCell + layout.unlockGap),
                layout.unlockCell, layout.unlockCell);
            UnlockEntry unlock = entry.unlocks.get(i);

            // The whole icon is one click target; the corner inputs are purely decorative here.
            if (cellRect.contains(mouseX, mouseY)) {
                openUnlock(unlock);
                return true;
            }
        }
        return false;
    }

    private void select(ResourceLocation id) {
        this.autoSelectFromQueue = false;
        if (this.selected == null || !this.selected.equals(id)) {
            this.selected = id;
            this.detailsScroll = 0;
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingTree && button == 0) {
            treeScrollX = treeDragStartPanX + (int) Math.round(mouseX - treeDragStartX);
            treeScrollY = treeDragStartPanY + (int) Math.round(mouseY - treeDragStartY);
            clampTreePan();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0)
            draggingTree = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void playButtonClick() {
        Minecraft.getInstance().getSoundManager().play(
            SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (detailsRect.contains(mouseX, mouseY)) {
            this.detailsScroll -= (int) Math.round(delta * 18.0D);
            return true;
        }
        if (listRect.contains(mouseX, mouseY)) {
            this.listScroll -= (int) Math.round(delta * 18.0D);
            return true;
        }
        if (treeInner().contains(mouseX, mouseY)) {
            if (hasShiftDown())
                this.treeScrollX += (int) Math.round(delta * 24.0D);
            else
                this.treeScrollY += (int) Math.round(delta * 24.0D);
            clampTreePan();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (AllKeys.OPEN_RESEARCH.matches(keyCode, scanCode)
            || Minecraft.getInstance().options.keyInventory.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ---------------------------------------------------------------------------------------------
    // Geometry & hit testing

    private Rect treeInner() {
        return new Rect(treeRect.x() + 2, treeRect.y() + HEADER_H + 2,
            treeRect.w() - 4, treeRect.h() - HEADER_H - 4);
    }

    private Rect listInner() {
        return new Rect(listRect.x() + 2, listRect.y() + HEADER_H + 2,
            listRect.w() - 4, Math.max(4, listRect.h() - HEADER_H - 4));
    }

    private Rect listScrollRect() {
        return new Rect(listRect.right() - 3, listRect.y() + HEADER_H, 3,
            Math.max(4, listRect.h() - HEADER_H - 2));
    }

    private Rect closeButtonRect() {
        return new Rect(treeRect.right() - 16, treeRect.y() + 3, 11, 11);
    }

    private Rect startButton() {
        int width = Math.max(20, (detailsRect.w() - 12 - GAP) / 2);
        return new Rect(detailsRect.x() + 6, detailsRect.bottom() - 19, width, 15);
    }

    private Rect unresearchButton() {
        int width = Math.max(20, (detailsRect.w() - 12 - GAP) / 2);
        return new Rect(detailsRect.x() + 6 + width + GAP, detailsRect.bottom() - 19, width, 15);
    }

    private int listColumns(Rect inner) {
        return Math.max(1, (Math.max(1, inner.w() - 4) + LIST_GAP) / (LIST_CELL + LIST_GAP));
    }

    @Nullable
    private ResearchViewModel.TechEntry selectedEntry() {
        return selected == null ? null : byId.get(selected);
    }

    private List<TechEntry> displayEntries() {
        List<TechEntry> result = new ArrayList<>(sortedEntries);
        // Available first, then in-progress, locked in the middle, researched last.
        result.sort(Comparator
            .comparingInt((TechEntry entry) -> stateRank(Util.getState(level, entry.node)))
            .thenComparing(entry -> entry.title.getString().toLowerCase(Locale.ROOT)));
        return result;
    }

    private static int stateRank(Util.State state) {
        return switch (state) {
            case AVAILABLE -> 0;
            case IN_PROGRESS -> 1;
            case LOCKED -> 2;
            case RESEARCHED -> 3;
        };
    }

    @Nullable
    private ResearchViewModel.TechEntry nodeAt(double mouseX, double mouseY) {
        Rect inner = treeInner();
        if (!inner.contains(mouseX, mouseY))
            return null;
        ensureRenderTree();
        if (renderTree == null)
            return null;
        clampTreePan();
        int originX = treeOriginX();
        int originY = treeOriginY();
        for (Map.Entry<TechTreeLayout.Node, Rect> entry : renderTree.rects.entrySet()) {
            Rect rect = entry.getValue();
            Rect screen = new Rect(originX + rect.x(), originY + rect.y(), rect.w(), rect.h());
            if (!screen.contains(mouseX, mouseY))
                continue;
            TechEntry tech = byId.get(entry.getKey().inner.recipe.id);
            if (tech != null)
                return tech;
        }
        return null;
    }

    @Nullable
    private ResearchViewModel.TechEntry listEntryAt(double mouseX, double mouseY) {
        Rect inner = listInner();
        if (!inner.contains(mouseX, mouseY))
            return null;
        List<TechEntry> list = displayEntries();
        int columns = listColumns(inner);
        double localX = mouseX - inner.x() - 4;
        double localY = mouseY - inner.y() - 2 + listScroll;
        if (localX < 0 || localY < 0)
            return null;
        int column = (int) (localX / (LIST_CELL + LIST_GAP));
        int row = (int) (localY / (LIST_CELL + LIST_GAP));
        if (column < 0 || column >= columns)
            return null;
        double inCellX = localX % (LIST_CELL + LIST_GAP);
        double inCellY = localY % (LIST_CELL + LIST_GAP);
        if (inCellX > LIST_CELL || inCellY > LIST_CELL)
            return null;
        int index = row * columns + column;
        return index >= 0 && index < list.size() ? list.get(index) : null;
    }

    // ---------------------------------------------------------------------------------------------
    // Colours

    private static int stateHead(Util.State state) {
        return switch (state) {
            case RESEARCHED -> 0xFF46763E;
            case IN_PROGRESS -> 0xFF8E6C26;
            case AVAILABLE -> 0xFF6E5520;
            default -> 0xFF4E2A2A;
        };
    }

    private static int stateBody(Util.State state) {
        return switch (state) {
            case RESEARCHED -> 0xFF35582F;
            case IN_PROGRESS -> 0xFF665020;
            case AVAILABLE -> 0xFF4E3D16;
            default -> 0xFF3E2222;
        };
    }

    private static int stateBar(Util.State state) {
        return switch (state) {
            case RESEARCHED -> 0xFF5C8F3A;
            case IN_PROGRESS -> 0xFFB8862B;
            case AVAILABLE -> 0xFF8C6B26;
            default -> 0xFF5A3030;
        };
    }

    private record Rect(int x, int y, int w, int h) {
        private static final Rect EMPTY = new Rect(0, 0, 0, 0);

        int right() {
            return x + w;
        }

        int bottom() {
            return y + h;
        }

        int cx() {
            return x + w / 2;
        }

        int cy() {
            return y + h / 2;
        }

        boolean contains(double px, double py) {
            return px >= x && px < x + w && py >= y && py < y + h;
        }
    }
}
