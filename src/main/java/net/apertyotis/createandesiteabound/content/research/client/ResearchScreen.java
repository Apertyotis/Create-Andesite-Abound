package net.apertyotis.createandesiteabound.content.research.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.gui.ILightingSettings;
import com.simibubi.create.foundation.gui.element.GuiGameElement;
import com.simibubi.create.foundation.item.render.PartialItemModelRenderer;
import com.simibubi.create.foundation.utility.AnimationTickHolder;
import net.apertyotis.createandesiteabound.AllKeys;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.compat.jei.CAAJEI;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.apertyotis.createandesiteabound.content.research.network.RequestResearchDataPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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
    private static final int TREE_PAD = 12;
    private static final int TREE_ROW_GAP = 26;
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

    private List<ResearchViewModel.TechEntry> entries = Collections.emptyList();
    private final Map<ResourceLocation, ResearchViewModel.TechEntry> byId = new HashMap<>();
    private List<ResearchViewModel.TechEntry> sortedEntries = Collections.emptyList();
    private @Nullable ResourceLocation selected;

    private int listScroll;
    private int detailsScroll;
    private int treeScrollX;
    private int treeScrollY;

    private @Nullable ResearchViewModel.Icon hoveredIcon;
    private @Nullable ResearchViewModel.TechEntry hoveredQueueEntry;
    private int refreshCooldown = 20;
    private boolean autoSelectFromQueue = true;

    private Rect queueRect = Rect.EMPTY;
    private Rect detailsRect = Rect.EMPTY;
    private Rect listRect = Rect.EMPTY;
    private Rect treeRect = Rect.EMPTY;

    public ResearchScreen(@Nullable ResourceLocation initialFocus) {
        super(Component.translatable("caa.research.ui.title"));
        this.initialFocus = initialFocus;
    }

    public static void open(@Nullable ResourceLocation focus) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null)
            return;
        // Refresh the client replica before showing the screen; the UI reads it dynamically.
        AllPackets.getChannel().sendToServer(new RequestResearchDataPacket());
        mc.setScreen(new ResearchScreen(focus));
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
            List<ResourceLocation> queue = ResearchViewModel.getQueue(level);
            if (!queue.isEmpty() && byId.containsKey(queue.get(0)))
                select(queue.get(0));
        }
    }

    @Override
    protected void init() {
        super.init();
        this.level = minecraft == null ? null : minecraft.level;
        rebuildData();
        layoutRects();
    }

    private void rebuildData() {
        if (level == null) {
            entries = Collections.emptyList();
            sortedEntries = Collections.emptyList();
            byId.clear();
            selected = null;
            return;
        }

        entries = ResearchViewModel.collect(level);
        byId.clear();
        for (ResearchViewModel.TechEntry entry : entries)
            byId.put(entry.id, entry);

        sortedEntries = new ArrayList<>(entries);
        sortedEntries.sort(Comparator.comparing(entry -> entry.title.getString().toLowerCase(Locale.ROOT)));

        if (selected == null || !byId.containsKey(selected)) {
            if (initialFocus != null && byId.containsKey(initialFocus)) {
                selected = initialFocus;
                autoSelectFromQueue = false;
            } else {
                List<ResourceLocation> queue = ResearchViewModel.getQueue(level);
                if (!queue.isEmpty() && byId.containsKey(queue.get(0))) {
                    selected = queue.get(0);
                    autoSelectFromQueue = false;
                } else {
                    List<ResearchViewModel.TechEntry> display = displayEntries();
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
        int leftW = Mth.clamp(Math.round(this.width * 0.34F), 168, 300);
        leftW = Math.max(60, Math.min(leftW, this.width - 84 - MARGIN * 3));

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

    // ---------------------------------------------------------------------------------------------
    // Rendering

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.hoveredIcon = null;
        this.hoveredQueueEntry = null;
        layoutRects();

        graphics.fill(0, 0, this.width, this.height, 0x8C0D0D0D);

        drawQueue(graphics, mouseX, mouseY);
        drawDetails(graphics, mouseX, mouseY, partialTick);
        drawList(graphics, mouseX, mouseY);
        drawTree(graphics, mouseX, mouseY, partialTick);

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
        List<ResourceLocation> queue = level == null ? Collections.emptyList() : ResearchViewModel.getQueue(level);
        if (queue.isEmpty())
            return;

        int side = queueSide();
        for (int i = 0; i < queue.size(); i++) {
            Rect cell = queueCellRect(i);
            if (cell.right() > queueRect.right() - 4)
                break;
            graphics.fill(cell.x(), cell.y(), cell.right(), cell.bottom(), 0xFF171717);
            graphics.fill(cell.x() + 1, cell.y() + 1, cell.right() - 1, cell.bottom() - 1, 0xFF343434);

            ResearchViewModel.TechEntry entry = byId.get(queue.get(i));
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
        List<ResourceLocation> queue = ResearchViewModel.getQueue(level);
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

    private record CostCell(ResearchViewModel.CostEntry entry, int x, int y) {}

    private DetailsLayout layoutDetails(ResearchViewModel.TechEntry entry, int width) {
        DetailsLayout layout = new DetailsLayout();
        int y = 0;

        if (!entry.recipe.special) {
            layout.costLabelY = y;
            y += 10;
            layout.costTop = y;

            int cx = 0;
            int cy = y;
            boolean first = true;
            for (ResearchViewModel.CostEntry cost : entry.costEntries) {
                int submitted = ResearchViewModel.getSubmitted(level, entry.id, cost);
                int cell = 19 + this.font.width(cost.label(submitted)) + 6;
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
        if (entry.hasDescription) {
            descHeight = this.font.split(entry.description, width).size() * 10;
        }
        layout.height = layout.descTop + descHeight;
        return layout;
    }

    private void drawDetails(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawPanel(graphics, detailsRect, null);
        ResearchViewModel.TechEntry entry = selectedEntry();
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

        ResearchViewModel.State state = ResearchViewModel.getState(level, entry.node);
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
                int submittedTime = ResearchViewModel.getSubmittedTime(level, entry.id, entry.recipe.duration);
                String time = formatDuration(submittedTime, entry.recipe.duration);
                graphics.drawString(this.font, time, x + width - this.font.width(time),
                    yOff + layout.costLabelY, 0xFFD8D8D8, false);
            }

            for (CostCell cell : layout.costCells) {
                int cellX = x + cell.x();
                int cellY = yOff + cell.y();
                ResearchViewModel.CostEntry cost = cell.entry();
                ResearchViewModel.Icon icon = cost.iconAt(partialTick);
                Rect iconRect = new Rect(cellX, cellY, 16, 16);
                if (icon != null)
                    renderIcon(graphics, icon, cellX + 8, cellY + 8, 1.0F);
                if (icon != null && hoverArea && iconRect.contains(mouseX, mouseY))
                    drawHoverHighlight(graphics, iconRect);
                if (icon != null && hoverArea)
                    hoverIcon(icon, iconRect, mouseX, mouseY);
                int submitted = ResearchViewModel.getSubmitted(level, entry.id, cost);
                graphics.drawString(this.font, cost.label(submitted), cellX + 18, cellY + 3, 0xFFD8D8D8, false);
            }
        }

        graphics.drawString(this.font, Component.translatable("caa.research.ui.unlocks"), x,
            yOff + layout.unlocksLabelY, 0xFFB5B5B5, false);

        for (int i = 0; i < entry.unlocks.size(); i++) {
            int column = i % layout.unlockColumns;
            int row = i / layout.unlockColumns;
            int cellX = x + column * (layout.unlockCell + layout.unlockGap);
            int cellY = yOff + layout.unlocksTop + row * (layout.unlockCell + layout.unlockGap);
            ResearchViewModel.Unlock unlock = entry.unlocks.get(i);

            Rect cellRect = new Rect(cellX, cellY, layout.unlockCell, layout.unlockCell);
            renderIcon(graphics, unlock.icon, cellRect.cx(), cellRect.cy(), 1.0F);
            if (hoverArea)
                hoverIcon(unlock.icon, cellRect, mouseX, mouseY);

            // Corner icons overlap the icon (JEI catalyst style) and never take extra space.
            // They are decorative: the whole icon opens the recipe, and they have no tooltip.
            int miniSize = 8;
            int anchorX = cellRect.right() + 3;
            int anchorY = cellRect.bottom() + 3;
            for (int j = 0; j < unlock.corners.size() && j < 4; j++) {
                int ox = anchorX - miniSize - (j % 2) * miniSize;
                int oy = anchorY - miniSize - (j / 2) * miniSize;
                renderItemStack(graphics, unlock.corners.get(j),
                    ox + miniSize / 2, oy + miniSize / 2, miniSize / 16.0F, 170.0F);
            }

            if (hoverArea && cellRect.contains(mouseX, mouseY))
                drawHoverHighlight(graphics, cellRect);
        }

        if (entry.hasDescription) {
            List<FormattedCharSequence> lines = this.font.split(entry.description, width);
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
        boolean minutes = total >= 1200;
        boolean seconds = !minutes && total >= 20;
        String unit = Component.translatable(
            minutes ? "caa.unit.min" : seconds ? "caa.unit.sec" : "caa.unit.tick").getString();
        if (submitted > 0)
            return durationValue(submitted, seconds, minutes) + "/" + durationValue(total, seconds, minutes) + " " + unit;
        return durationValue(total, seconds, minutes) + " " + unit;
    }

    private static String durationValue(int ticks, boolean seconds, boolean minutes) {
        if (minutes)
            return String.format(Locale.ROOT, "%.1f", ticks / 1200.0F);
        if (seconds)
            return String.format(Locale.ROOT, "%.1f", ticks / 20.0F);
        return Integer.toString(ticks);
    }

    private boolean isInDetailsView(double mouseX, double mouseY, int viewTop, int viewBottom) {
        return mouseX >= detailsRect.x() && mouseX < detailsRect.right()
            && mouseY >= viewTop && mouseY < viewBottom;
    }

    private void drawDetailButtons(GuiGraphics graphics, ResearchViewModel.State state,
                                   ResearchViewModel.TechEntry entry, int mouseX, int mouseY) {
        Rect start = startButton();
        Rect unresearch = unresearchButton();
        boolean canAdd = canAddToQueue(entry, state);
        boolean canRemove = ResearchViewModel.isQueued(level, entry.id);

        drawButton(graphics, start, Component.translatable("caa.research.ui.start"),
            start.contains(mouseX, mouseY), canAdd);
        drawButton(graphics, unresearch, Component.translatable("caa.research.ui.unresearch"),
            unresearch.contains(mouseX, mouseY), canRemove);
    }

    private boolean canAddToQueue(ResearchViewModel.TechEntry entry, ResearchViewModel.State state) {
        if (entry.recipe.special || state != ResearchViewModel.State.AVAILABLE)
            return false;
        if (ResearchViewModel.isQueued(level, entry.id))
            return false;
        return ResearchViewModel.getQueue(level).size() < PlayerResearchData.QUEUE_MAX_SIZE;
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

        List<ResearchViewModel.TechEntry> list = displayEntries();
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
            ResearchViewModel.TechEntry entry = list.get(i);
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

    private void drawListCell(GuiGraphics graphics, ResearchViewModel.TechEntry entry, Rect cell,
                              boolean selected, boolean hovered) {
        ResearchViewModel.State state = ResearchViewModel.getState(level, entry.node);
        float progress = ResearchViewModel.getProgressFraction(level, entry.id);
        // Keep showing partial progress even after the research left the queue (canceled).
        boolean showProgress = progress > 0.0F && progress < 1.0F;
        int barHeight = 4;

        int border = selected ? COL_SELECTED : hovered ? 0xFFBDBDBD : 0xFF1A1A1A;
        graphics.fill(cell.x(), cell.y(), cell.right(), cell.bottom(), border);
        graphics.fill(cell.x() + 1, cell.y() + 1, cell.right() - 1, cell.bottom() - 1,
            stateBody(state));
        graphics.fill(cell.x() + 1, cell.bottom() - barHeight, cell.right() - 1, cell.bottom() - 1,
            stateBar(state));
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

    private static final class TreeLayout {
        final Map<ResourceLocation, Rect> rects = new HashMap<>();
        final List<ResearchViewModel.TechEntry> parents = new ArrayList<>();
        final List<ResearchViewModel.TechEntry> children = new ArrayList<>();
        @Nullable ResearchViewModel.TechEntry selected;
        int size = 40;
        int gap = 18;
        int rowGap = TREE_ROW_GAP;
        int contentW;
        int contentH;
    }

    private TreeLayout computeTreeLayout() {
        TreeLayout layout = new TreeLayout();
        ResearchViewModel.TechEntry selectedEntry = selectedEntry();
        Rect inner = treeInner();
        if (selectedEntry == null || inner.w() <= 0 || inner.h() <= 0)
            return layout;

        layout.selected = selectedEntry;
        layout.parents.addAll(resolveNodes(selectedEntry.node.parents));
        layout.children.addAll(resolveNodes(selectedEntry.node.children));

        int maxCount = Math.max(1, Math.max(layout.parents.size(), layout.children.size()));
        int available = Math.max(20, inner.w() - TREE_PAD * 2);

        int needed = maxCount * layout.size + (maxCount - 1) * layout.gap;
        if (needed > available && maxCount > 1) {
            layout.gap = 4;
            needed = maxCount * layout.size + (maxCount - 1) * layout.gap;
            if (needed > available)
                layout.size = Math.max(16, (available - (maxCount - 1) * layout.gap) / maxCount);
        }

        int rows = (layout.parents.isEmpty() ? 0 : 1) + 1 + (layout.children.isEmpty() ? 0 : 1);
        int widest = Math.max(layout.parents.size(), Math.max(1, layout.children.size()));
        layout.contentW = widest * layout.size + Math.max(0, widest - 1) * layout.gap;
        layout.contentH = rows * layout.size + Math.max(0, rows - 1) * layout.rowGap;

        if (layout.contentW <= inner.w())
            treeScrollX = 0;
        else
            treeScrollX = Mth.clamp(treeScrollX, inner.w() - layout.contentW, 0);
        if (layout.contentH <= inner.h())
            treeScrollY = 0;
        else
            treeScrollY = Mth.clamp(treeScrollY, inner.h() - layout.contentH, 0);

        int contentX = layout.contentW < inner.w()
            ? inner.x() + (inner.w() - layout.contentW) / 2
            : inner.x() + treeScrollX;
        int contentY = layout.contentH < inner.h()
            ? inner.y() + (inner.h() - layout.contentH) / 2
            : inner.y() + treeScrollY;

        if (!layout.parents.isEmpty()) {
            placeRow(layout, layout.parents, contentX, contentY);
            contentY += layout.size + layout.rowGap;
        }
        layout.rects.put(selectedEntry.id,
            new Rect(contentX + (layout.contentW - layout.size) / 2, contentY, layout.size, layout.size));
        contentY += layout.size + layout.rowGap;
        if (!layout.children.isEmpty())
            placeRow(layout, layout.children, contentX, contentY);

        return layout;
    }

    private List<ResearchViewModel.TechEntry> resolveNodes(List<TechTreeManager.Node> nodes) {
        List<ResearchViewModel.TechEntry> result = new ArrayList<>();
        Set<ResourceLocation> seen = new HashSet<>();
        for (TechTreeManager.Node node : nodes) {
            if (node == null || node.recipe == null || node.recipe.id == null)
                continue;
            if (!seen.add(node.recipe.id))
                continue;
            ResearchViewModel.TechEntry entry = byId.get(node.recipe.id);
            if (entry != null)
                result.add(entry);
        }
        result.sort(Comparator.comparing(entry -> entry.title.getString().toLowerCase(Locale.ROOT)));
        return result;
    }

    private void drawTree(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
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

        TreeLayout layout = computeTreeLayout();
        if (layout.selected == null) {
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.select"),
                inner.cx(), inner.cy() - 4, 0xFF9C9C9C);
            return;
        }

        Rect selectedRect = layout.rects.get(layout.selected.id);
        if (selectedRect == null)
            return;

        graphics.enableScissor(inner.x(), inner.y(), inner.right(), inner.bottom());

        if (!layout.parents.isEmpty()) {
            for (ResearchViewModel.TechEntry entry : layout.parents) {
                Rect parent = layout.rects.get(entry.id);
                if (parent == null)
                    continue;
                drawConnector(graphics, parent.cx(), parent.bottom(), selectedRect.cx(), selectedRect.y());
            }
        }
        if (!layout.children.isEmpty()) {
            for (ResearchViewModel.TechEntry entry : layout.children) {
                Rect child = layout.rects.get(entry.id);
                if (child == null)
                    continue;
                drawConnector(graphics, selectedRect.cx(), selectedRect.bottom(), child.cx(), child.y());
            }
        }

        if (!layout.parents.isEmpty()) {
            for (ResearchViewModel.TechEntry entry : layout.parents) {
                Rect rect = layout.rects.get(entry.id);
                if (rect != null)
                    drawNodeCard(graphics, entry, rect, rect.contains(mouseX, mouseY), partialTick);
            }
        }
        drawNodeCard(graphics, layout.selected, selectedRect, selectedRect.contains(mouseX, mouseY), partialTick);
        for (ResearchViewModel.TechEntry entry : layout.children) {
            Rect rect = layout.rects.get(entry.id);
            if (rect != null)
                drawNodeCard(graphics, entry, rect, rect.contains(mouseX, mouseY), partialTick);
        }

        graphics.disableScissor();

        if (layout.contentH > inner.h())
            drawVScrollbar(graphics, treeScrollRect(),
                inner.h(), layout.contentH, -treeScrollY);
        if (layout.contentW > inner.w())
            drawHScrollbar(graphics, new Rect(inner.x(), treeRect.bottom() - 4, inner.w(), 3),
                inner.w(), layout.contentW, -treeScrollX);

        if (entries.isEmpty())
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.empty"),
                inner.cx(), inner.cy() - 4, 0xFF9C9C9C);
    }

    private void placeRow(TreeLayout layout, List<ResearchViewModel.TechEntry> row, int contentX, int rowY) {
        int rowWidth = row.size() * layout.size + Math.max(0, row.size() - 1) * layout.gap;
        int x = contentX + (layout.contentW - rowWidth) / 2;
        for (ResearchViewModel.TechEntry entry : row) {
            layout.rects.put(entry.id, new Rect(x, rowY, layout.size, layout.size));
            x += layout.size + layout.gap;
        }
    }

    private void drawNodeCard(GuiGraphics graphics, ResearchViewModel.TechEntry entry, Rect rect, boolean hovered,
                              float partialTick) {
        ResearchViewModel.State state = ResearchViewModel.getState(level, entry.node);
        boolean selectedNode = entry.id.equals(selected);
        int border = selectedNode ? COL_SELECTED : hovered ? 0xFFE8E8E8 : 0xFF121212;
        int barHeight = Math.max(5, rect.h() / 5);
        int iconArea = rect.h() - barHeight;
        float iconScale = Math.max(0.6F, iconArea / 32.0F);

        graphics.fill(rect.x() - 1, rect.y() - 1, rect.right() + 1, rect.bottom() + 1, border);
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), stateBody(state));
        graphics.fill(rect.x() + 1, rect.y() + 1, rect.right() - 1, rect.bottom() - barHeight - 1,
            stateHead(state));
        graphics.fill(rect.x() + 1, rect.bottom() - barHeight, rect.right() - 1, rect.bottom() - 1,
            stateBar(state));

        renderIcon(graphics, entry.icon, rect.cx(), rect.y() + iconArea / 2 + 1, iconScale);

        int mini = Math.max(4, rect.w() / 9);
        int iconX = rect.x() + 2;
        for (int i = 0; i < entry.costEntries.size() && i < 4; i++) {
            ResearchViewModel.Icon costIcon = entry.costEntries.get(i).iconAt(partialTick);
            if (costIcon != null)
                renderIcon(graphics, costIcon, iconX + mini / 2, rect.bottom() - barHeight / 2, mini / 16.0F);
            iconX += mini + 1;
        }
    }

    private void drawConnector(GuiGraphics graphics, int parentX, int parentY, int childX, int childY) {
        int midY = parentY + Math.max(5, (childY - parentY) / 2);
        int tipY = childY - 2; // keep the arrow head just above the child card's border
        graphics.fill(parentX, parentY, parentX + 1, midY, COL_CONNECTOR);
        int left = Math.min(parentX, childX);
        int right = Math.max(parentX, childX);
        graphics.fill(left, midY, right + 1, midY + 1, COL_CONNECTOR);
        graphics.fill(childX, midY, childX + 1, tipY - 3, COL_CONNECTOR);
        graphics.fill(childX - 2, tipY - 3, childX + 3, tipY - 2, COL_CONNECTOR);
        graphics.fill(childX - 1, tipY - 2, childX + 2, tipY - 1, COL_CONNECTOR);
        graphics.fill(childX, tipY - 1, childX + 1, tipY, COL_CONNECTOR);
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

    private void drawHScrollbar(GuiGraphics graphics, Rect track, int viewportWidth, int contentWidth, int scroll) {
        graphics.fill(track.x(), track.y(), track.right(), track.bottom(), 0xFF1A1A1A);
        int trackWidth = track.w();
        int thumbWidth = Math.max(10, (int) ((long) trackWidth * viewportWidth / Math.max(1, contentWidth)));
        int maxScroll = Math.max(1, contentWidth - viewportWidth);
        int clampedScroll = Mth.clamp(scroll, 0, maxScroll);
        int thumbX = track.x() + (int) ((long) (trackWidth - thumbWidth) * clampedScroll / maxScroll);
        graphics.fill(thumbX, track.y(), thumbX + thumbWidth, track.bottom(), 0xFF6E6E6E);
    }

    private void drawCross(GuiGraphics graphics, int x, int y, int size, int color) {
        for (int i = 0; i < size; i++) {
            graphics.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            graphics.fill(x + size - 1 - i, y + i, x + size - i, y + i + 1, color);
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Icon rendering

    private void renderIcon(GuiGraphics graphics, ResearchViewModel.Icon icon, int centerX, int centerY, float scale) {
        if (icon == null || icon.isEmpty())
            return;
        if (icon.isFluid())
            renderFluid(graphics, icon.fluidStack(), centerX, centerY,
                Math.max(4, Math.round(16.0F * scale)));
        else
            renderItemStack(graphics, icon.itemStack(), centerX, centerY, scale);
    }

    private void renderItemStack(GuiGraphics graphics, ItemStack stack, int centerX, int centerY, float scale) {
        renderItemStack(graphics, stack, centerX, centerY, scale, 150.0F);
    }

    @SuppressWarnings("UnstableApiUsage")
    private void renderItemStack(GuiGraphics graphics, ItemStack stack, int centerX, int centerY,
                                 float scale, float z) {
        if (stack.isEmpty() || scale <= 0.0F)
            return;
        int size = Math.max(1, Math.round(16.0F * scale));
        BakedModel model = Minecraft.getInstance().getItemRenderer().getModel(stack, level, null, 0);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, z);
        pose.scale(size, -size, 1.0F);
        model = ForgeHooksClient.handleCameraTransforms(pose, model, ItemDisplayContext.GUI, false);
        PartialItemModelRenderer
            .of(stack, ItemDisplayContext.GUI, pose, graphics.bufferSource(), OverlayTexture.NO_OVERLAY)
            .renderGlowing(model, LightTexture.FULL_BRIGHT);
        pose.popPose();
        graphics.flush();
    }

    private void renderFluid(GuiGraphics graphics, FluidStack fluid, int centerX, int centerY, int size) {
        if (fluid.isEmpty() || size <= 0)
            return;
        int x = centerX - size / 2;
        int y = centerY - size / 2;
        GuiGameElement.of(fluid.getFluid())
            .<GuiGameElement.GuiRenderBuilder>at(x, y + size, 100)
            .lighting(ILightingSettings.DEFAULT_FLAT)
            .scale(size)
            .render(graphics);
    }

    private void hoverIcon(ResearchViewModel.Icon icon, Rect rect, int mouseX, int mouseY) {
        if (icon == null || icon.isEmpty() || !rect.contains(mouseX, mouseY))
            return;
        this.hoveredIcon = icon;
    }

    /**
     * Vanilla-style white hover highlight. Drawn at a z above item icons (z = 150) and fluid icons
     * (z = 100) so the highlight is not hidden behind them.
     */
    private void drawHoverHighlight(GuiGraphics graphics, Rect rect) {
        graphics.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), 200, 0x40FFFFFF);
    }

    private void drawHoverTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredIcon != null) {
            if (this.hoveredIcon.isFluid()) {
                FluidStack fluid = this.hoveredIcon.fluidStack();
                List<Component> lines = new ArrayList<>();
                lines.add(fluid.getDisplayName());
                ResourceLocation fluidId = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
                if (fluidId != null) {
                    if (Minecraft.getInstance().options.advancedItemTooltips)
                        lines.add(Component.literal(fluidId.toString()).withStyle(ChatFormatting.DARK_GRAY));
                    ModList.get().getModContainerById(fluidId.getNamespace()).ifPresent(container ->
                        lines.add(Component.literal(container.getModInfo().getDisplayName())
                            .withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC)));
                }
                graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            } else {
                graphics.renderTooltip(this.font, this.hoveredIcon.itemStack(), mouseX, mouseY);
            }
            return;
        }

        if (this.hoveredQueueEntry != null) {
            drawTechTooltip(graphics, this.hoveredQueueEntry, mouseX, mouseY);
            return;
        }

        ResearchViewModel.TechEntry entry = nodeAt(mouseX, mouseY);
        if (entry == null)
            entry = listEntryAt(mouseX, mouseY);
        if (entry != null)
            drawTechTooltip(graphics, entry, mouseX, mouseY);
    }

    private void drawTechTooltip(GuiGraphics graphics, ResearchViewModel.TechEntry entry, int mouseX, int mouseY) {
        ResearchViewModel.State state = ResearchViewModel.getState(level, entry.node);
        List<Component> lines = new ArrayList<>();
        lines.add(entry.title.copy().withStyle(ChatFormatting.GOLD));
        lines.add(ResearchViewModel.stateLabel(state).copy().withStyle(switch (state) {
            case RESEARCHED -> ChatFormatting.GREEN;
            case AVAILABLE, IN_PROGRESS -> ChatFormatting.GOLD;
            default -> ChatFormatting.GRAY;
        }));
        if (entry.hasDescription) {
            String remaining = entry.description.getString();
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

        ResearchViewModel.TechEntry queued = queueEntryAt(mouseX, mouseY);
        if (queued != null) {
            select(queued.id);
            return true;
        }

        ResearchViewModel.TechEntry node = nodeAt(mouseX, mouseY);
        if (node != null) {
            select(node.id);
            return true;
        }

        ResearchViewModel.TechEntry listEntry = listEntryAt(mouseX, mouseY);
        if (listEntry != null) {
            select(listEntry.id);
            return true;
        }

        ResearchViewModel.TechEntry entry = selectedEntry();
        if (entry != null && !entry.recipe.special) {
            if (startButton().contains(mouseX, mouseY)) {
                ResearchViewModel.State state = ResearchViewModel.getState(level, entry.node);
                if (canAddToQueue(entry, state)) {
                    playButtonClick();
                    ResearchData.sendResearchQueueAdd(entry.id);
                }
                return true;
            }
            if (unresearchButton().contains(mouseX, mouseY)) {
                if (ResearchViewModel.isQueued(level, entry.id)) {
                    playButtonClick();
                    ResearchData.sendResearchQueueRemove(entry.id);
                }
                return true;
            }
        }

        return handleDetailsIconClick(mouseX, mouseY, AnimationTickHolder.getPartialTicks());
    }

    // ---------------------------------------------------------------------------------------------
    // JEI integration

    private void openIngredient(ResearchViewModel.Icon icon) {
        if (icon == null || icon.isEmpty())
            return;
        if (icon.isFluid())
            CAAJEI.showRecipesForFluid(icon.fluidStack());
        else
            CAAJEI.showRecipesForItem(icon.itemStack());
    }

    private void openUnlock(ResearchViewModel.Unlock unlock) {
        if (unlock.recipe != null)
            CAAJEI.showRecipe(unlock.recipe, level == null ? null : level.registryAccess());
        else
            openIngredient(unlock.icon);
    }

    /**
     * Handles clicks on the cost icons (show recipes for the ingredient, like JEI's R key) and on
     * the unlock icons (open the exact recipe, like clicking a JEI bookmark).
     */
    private boolean handleDetailsIconClick(double mouseX, double mouseY, float partialTick) {
        ResearchViewModel.TechEntry entry = selectedEntry();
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
                ResearchViewModel.Icon icon = cell.entry().iconAt(partialTick);
                if (icon != null)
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
            ResearchViewModel.Unlock unlock = entry.unlocks.get(i);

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
            this.treeScrollX = 0;
            this.treeScrollY = 0;
        }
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
            TreeLayout layout = computeTreeLayout();
            if (hasShiftDown() && layout.contentW > treeInner().w())
                this.treeScrollX += (int) Math.round(delta * 24.0D);
            else
                this.treeScrollY += (int) Math.round(delta * 24.0D);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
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

    private Rect treeScrollRect() {
        return new Rect(treeRect.right() - 4, treeRect.y() + HEADER_H, 3,
            treeRect.h() - HEADER_H - 2);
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

    private List<ResearchViewModel.TechEntry> displayEntries() {
        List<ResearchViewModel.TechEntry> result = new ArrayList<>(sortedEntries);
        // Available first, then in-progress, locked in the middle, researched last.
        result.sort(Comparator
            .comparingInt((ResearchViewModel.TechEntry entry) ->
                stateRank(ResearchViewModel.getState(level, entry.node)))
            .thenComparing(entry -> entry.title.getString().toLowerCase(Locale.ROOT)));
        return result;
    }

    private static int stateRank(ResearchViewModel.State state) {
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
        TreeLayout layout = computeTreeLayout();
        for (Map.Entry<ResourceLocation, Rect> entry : layout.rects.entrySet()) {
            if (entry.getValue().contains(mouseX, mouseY))
                return byId.get(entry.getKey());
        }
        return null;
    }

    @Nullable
    private ResearchViewModel.TechEntry listEntryAt(double mouseX, double mouseY) {
        Rect inner = listInner();
        if (!inner.contains(mouseX, mouseY))
            return null;
        List<ResearchViewModel.TechEntry> list = displayEntries();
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

    private static int stateHead(ResearchViewModel.State state) {
        return switch (state) {
            case RESEARCHED -> 0xFF46763E;
            case IN_PROGRESS -> 0xFF8E6C26;
            case AVAILABLE -> 0xFF6E5520;
            default -> 0xFF4E2A2A;
        };
    }

    private static int stateBody(ResearchViewModel.State state) {
        return switch (state) {
            case RESEARCHED -> 0xFF35582F;
            case IN_PROGRESS -> 0xFF665020;
            case AVAILABLE -> 0xFF4E3D16;
            default -> 0xFF3E2222;
        };
    }

    private static int stateBar(ResearchViewModel.State state) {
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
