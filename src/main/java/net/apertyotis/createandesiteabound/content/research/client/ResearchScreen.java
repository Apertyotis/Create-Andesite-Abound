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
import net.apertyotis.createandesiteabound.content.research.client.ResearchTreeGeometry.RenderTree;
import net.apertyotis.createandesiteabound.content.research.client.ResearchTreeGeometry.TreeEdge;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.apertyotis.createandesiteabound.content.research.client.ResearchTreeGeometry.*;

/** Research screen coordinating input, presentation snapshots and drawing. */
public class ResearchScreen extends Screen {

    private static final int MARGIN = 6;
    private static final int HEADER_H = 16;
    private static final int GAP = 4;
    private static final int QUEUE_H = 44;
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
    private final ResearchViewState viewState = new ResearchViewState();

    private final Map<ResourceLocation, TechEntry> byId = new HashMap<>();
    private ResearchPresentation presentation = ResearchPresentation.capture(null, List.of());
    private DetailsLayout detailsLayout = new DetailsLayout();
    private boolean initialized;
    private long layoutRevision = -1;
    private long progressRevision = -1;

    private @Nullable TechTreeLayout cachedTreeLayout;
    private @Nullable RenderTree renderTree;

    private int refreshCooldown = 20;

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
        if (viewState.autoSelectFromQueue && level != null) {
            List<ResourceLocation> queue = Util.getQueue(level);
            if (!queue.isEmpty() && byId.containsKey(queue.get(0)))
                selectAndCenter(queue.get(0));
        }
    }

    @Override
    protected void init() {
        super.init();
        this.level = minecraft == null ? null : minecraft.level;
        boolean firstOpen = !initialized;
        if (firstOpen || layoutRevision != TechTreeLayout.revision())
            rebuildData();
        prepareView();
        if (firstOpen)
            centerOnSelected();
        viewState.draggingTree = false;
        initialized = true;
    }

    private void rebuildData() {
        if (level == null) {
            byId.clear();
            presentation = ResearchPresentation.capture(null, List.of());
            viewState.selected = null;
            cachedTreeLayout = null;
            renderTree = null;
            layoutRevision = TechTreeLayout.revision();
            return;
        }

        List<TechEntry> entries = ResearchViewModel.collect(level);
        byId.clear();
        for (TechEntry entry : entries)
            byId.put(entry.id, entry);

        presentation = ResearchPresentation.capture(level, entries);
        progressRevision = ResearchData.clientRevision();
        cachedTreeLayout = null;
        renderTree = null;
        viewState.draggingTree = false;
        layoutRevision = TechTreeLayout.revision();

        if (viewState.selected == null || !byId.containsKey(viewState.selected)) {
            viewState.detailsScroll = 0;
            if (!initialized && initialFocus != null && byId.containsKey(initialFocus)) {
                viewState.selected = initialFocus;
                viewState.autoSelectFromQueue = false;
            } else {
                List<ResourceLocation> queue = Util.getQueue(level);
                if (!queue.isEmpty() && byId.containsKey(queue.get(0))) {
                    viewState.selected = queue.get(0);
                    viewState.autoSelectFromQueue = false;
                } else {
                    List<TechEntry> display = displayEntries();
                    viewState.selected = display.isEmpty() ? null : display.get(0).id;
                    // The queue may only arrive with the next client sync.
                    viewState.autoSelectFromQueue = true;
                }
            }
        }
    }

    /** Prepare derived geometry and constrain state before drawing or after an interaction. */
    private void prepareView() {
        layoutRects();
        TechEntry entry = selectedEntry();
        detailsLayout = entry == null ? new DetailsLayout()
            : layoutDetails(entry, Math.max(20, detailsRect.w() - 12));
        int detailsHeight = Math.max(1, detailsRect.h() - HEADER_H - 22);
        viewState.detailsScroll = Mth.clamp(viewState.detailsScroll, 0,
            Math.max(0, detailsLayout.height - detailsHeight));
        Rect inner = listInner();
        int rows = (presentation.entries.size() + listColumns(inner) - 1) / listColumns(inner);
        int contentHeight = rows * (LIST_CELL + LIST_GAP) + 2;
        viewState.listScroll = Mth.clamp(viewState.listScroll, 0, Math.max(0, contentHeight - inner.h() + 2));
        ensureRenderTree();
        clampTreePan();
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
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean changed = layoutRevision != TechTreeLayout.revision();
        if (changed)
            rebuildData();
        if (progressRevision != ResearchData.clientRevision()) {
            presentation = ResearchPresentation.capture(level, byId.values());
            progressRevision = ResearchData.clientRevision();
            changed = true;
        }
        if (changed)
            prepareView();

        graphics.fill(0, 0, this.width, this.height, 0x8C0D0D0D);

        drawQueue(graphics, mouseX, mouseY);
        drawDetails(graphics, mouseX, mouseY);
        drawList(graphics, mouseX, mouseY);
        drawTree(graphics, mouseX, mouseY);

        super.render(graphics, mouseX, mouseY, partialTick);

        drawHoverTooltip(graphics, mouseX, mouseY, hoverAt(mouseX, mouseY));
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
        List<ResourceLocation> queue = presentation.queue;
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
        List<ResourceLocation> queue = presentation.queue;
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
        int unlocksLabelY;
        int unlocksTop;
        int unlockCell = DETAIL_CELL;
        int unlockGap = DETAIL_CELL_GAP;
        int descTop;
        int height;
        final List<CostCell> costCells = new ArrayList<>();
        final List<UnlockCell> unlockCells = new ArrayList<>();
    }

    private record CostCell(CostEntry entry, int x, int y) {}
    private record UnlockCell(UnlockEntry entry, int x, int y) {}

    private DetailsLayout layoutDetails(TechEntry entry, int width) {
        DetailsLayout layout = new DetailsLayout();
        int y = 0;

        if (!entry.recipe.special) {
            layout.costLabelY = y;
            y += 10;

            int cx = 0;
            int cy = y;
            boolean first = true;
            for (CostEntry cost : entry.costs) {
                int submitted = presentation.submitted(entry, cost);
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
        for (int i = 0; i < entry.unlocks.size(); i++)
            layout.unlockCells.add(new UnlockCell(entry.unlocks.get(i),
                (i % columns) * (layout.unlockCell + layout.unlockGap),
                layout.unlocksTop + (i / columns) * (layout.unlockCell + layout.unlockGap)));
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

        DetailsLayout layout = detailsLayout;

        int yOff = viewTop - viewState.detailsScroll;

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
                int submittedTime = presentation.submittedTime(entry);
                String time = formatDuration(submittedTime, entry.recipe.duration);
                graphics.drawString(this.font, time, x + width - this.font.width(time),
                    yOff + layout.costLabelY, 0xFFD8D8D8, false);
            }

            for (CostCell cell : layout.costCells) {
                int cellX = x + cell.x();
                int cellY = yOff + cell.y();
                CostEntry cost = cell.entry();
                Rect iconRect = new Rect(cellX, cellY, 16, 16);
                renderIcon(graphics, cost.icon, cellX + 8, cellY + 8, 1.0F);
                if (hoverArea && iconRect.contains(mouseX, mouseY)) {
                    drawHoverHighlight(graphics, iconRect);
                }
                int submitted = presentation.submitted(entry, cost);
                graphics.drawString(this.font, cost.format(submitted), cellX + 18, cellY + 3, 0xFFD8D8D8, false);
            }
        }

        if (!entry.unlocks.isEmpty()) {
            graphics.drawString(this.font, Component.translatable("caa.research.ui.unlocks"), x,
                yOff + layout.unlocksLabelY, 0xFFB5B5B5, false);

            for (UnlockCell cell : layout.unlockCells) {
                int cellX = x + cell.x();
                int cellY = yOff + cell.y();
                UnlockEntry unlock = cell.entry();

                Rect cellRect = new Rect(cellX, cellY, layout.unlockCell, layout.unlockCell);
                renderIcon(graphics, unlock.icon, cellRect.cx(), cellRect.cy(), 1.0F);
                if (hoverArea && cellRect.contains(mouseX, mouseY)) {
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
                viewBottom - (detailsRect.y() + HEADER_H)), viewHeight, layout.height, viewState.detailsScroll);

        if (!entry.recipe.special)
            drawDetailButtons(graphics, entry, mouseX, mouseY);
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

    private void drawDetailButtons(GuiGraphics graphics, TechEntry entry, int mouseX, int mouseY) {
        Rect start = startButton();
        Rect unresearch = unresearchButton();
        boolean canAdd = presentation.canAdd(entry);
        boolean canRemove = presentation.isQueued(entry.id);

        drawButton(graphics, start, Component.translatable("caa.research.ui.start"),
            start.contains(mouseX, mouseY), canAdd);
        drawButton(graphics, unresearch, Component.translatable("caa.research.ui.unresearch"),
            unresearch.contains(mouseX, mouseY), canRemove);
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

        graphics.enableScissor(inner.x(), inner.y(), inner.right(), inner.bottom());
        for (int i = 0; i < list.size(); i++) {
            int column = i % columns;
            int row = i / columns;
            int x = inner.x() + 4 + column * (LIST_CELL + LIST_GAP);
            int y = inner.y() + 2 + row * (LIST_CELL + LIST_GAP) - viewState.listScroll;
            if (y + LIST_CELL < inner.y() || y > inner.bottom())
                continue;
            TechEntry entry = list.get(i);
            Rect cell = new Rect(x, y, LIST_CELL, LIST_CELL);
            drawListCell(graphics, entry, cell, entry.id.equals(viewState.selected), cell.contains(mouseX, mouseY));
        }
        graphics.disableScissor();

        if (contentHeight > inner.h())
            drawVScrollbar(graphics, listScrollRect(),
                inner.h(), contentHeight, viewState.listScroll);

        if (list.isEmpty())
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.empty"),
                inner.cx(), inner.cy() - 4, 0xFF9C9C9C);
    }

    private void drawListCell(
        GuiGraphics graphics, TechEntry entry, Rect cell, boolean isSelected, boolean hovered
    ) {
        Util.State state = presentation.state(entry);
        float progress = presentation.progress(entry);
        // Keep showing partial progress even after the research left the queue (canceled).
        boolean showProgress = progress > 0.0F && progress < 1.0F;
        int barHeight = 4;

        int border = isSelected ? COL_SELECTED : hovered ? 0xFFBDBDBD : 0xFF1A1A1A;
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
        renderTree = ResearchTreeGeometry.build(layout);
    }

    private int treeOriginX() {
        return treeInner().x() + viewState.treeScrollX;
    }

    private int treeOriginY() {
        return treeInner().y() + viewState.treeScrollY;
    }

    private void clampTreePan() {
        Rect inner = treeInner();
        if (renderTree == null) {
            viewState.treeScrollX = 0;
            viewState.treeScrollY = 0;
            return;
        }
        if (renderTree.contentW <= inner.w())
            viewState.treeScrollX = (inner.w() - renderTree.contentW) / 2;
        else
            viewState.treeScrollX = Mth.clamp(viewState.treeScrollX,
                inner.w() / 2 - renderTree.contentW + TREE_NODE_WIDTH / 2,
                inner.w() / 2 - TREE_NODE_WIDTH / 2);
        if (renderTree.contentH <= inner.h())
            viewState.treeScrollY = (inner.h() - renderTree.contentH) / 2;
        else
            viewState.treeScrollY = Mth.clamp(viewState.treeScrollY,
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
        viewState.treeScrollX = inner.w() / 2 - (rect.x() + rect.w() / 2);
        viewState.treeScrollY = inner.h() / 2 - (rect.y() + rect.h() / 2);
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

        if (renderTree == null) {
            graphics.drawCenteredString(this.font, Component.translatable("caa.research.ui.select"),
                inner.cx(), inner.cy() - 4, 0xFF9C9C9C);
            return;
        }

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
        return viewState.selected != null && (viewState.selected.equals(fromId) || viewState.selected.equals(toId));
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
        Util.State state = presentation.state(entry);
        boolean selectedNode = entry.id.equals(viewState.selected);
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

    private void drawHoverTooltip(GuiGraphics graphics, int mouseX, int mouseY, HoverTarget target) {
        Icon hoveredIcon = target.icon();
        TechEntry hoveredQueueEntry = target.tech();
        UnlockEntry hoveredUnlockEntry = target.unlock();
        if (hoveredUnlockEntry != null && hoveredUnlockEntry.title.getString().isEmpty()) {
            hoveredIcon = hoveredUnlockEntry.icon;
        }
        if (hoveredIcon != null) {
            if (hoveredIcon.isFluid) {
                FluidStack fluid = hoveredIcon.getFluid();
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
                graphics.renderTooltip(this.font, hoveredIcon.getItem(), mouseX, mouseY);
            }
            return;
        }

        if (hoveredQueueEntry != null) {
            drawTechTooltip(graphics, hoveredQueueEntry, mouseX, mouseY);
            return;
        }

        if (hoveredUnlockEntry != null) {
            List<Component> lines = new ArrayList<>();
            lines.add(hoveredUnlockEntry.title);
            addModName(lines, hoveredUnlockEntry.recipe.getId().getNamespace());
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        }
    }

    private void addModName(List<Component> lines, String namespace) {
        ModList.get().getModContainerById(namespace).ifPresent(container ->
            lines.add(Component.literal(container.getModInfo().getDisplayName())
                .withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC)));
    }

    private void drawTechTooltip(GuiGraphics graphics, TechEntry entry, int mouseX, int mouseY) {
        Util.State state = presentation.state(entry);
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
            viewState.draggingTree = true;
            viewState.treeDragStartX = mouseX;
            viewState.treeDragStartY = mouseY;
            viewState.treeDragStartPanX = viewState.treeScrollX;
            viewState.treeDragStartPanY = viewState.treeScrollY;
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
                ResearchPresentation latest = ResearchPresentation.capture(level, List.of(entry));
                Player player = Minecraft.getInstance().player;
                if (player != null && latest.canAdd(entry)) {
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

    /** A transient hit-test result, never stored as screen state. */
    private record HoverTarget(@Nullable Icon icon, @Nullable TechEntry tech, @Nullable UnlockEntry unlock) {
        static final HoverTarget NONE = new HoverTarget(null, null, null);
    }

    private HoverTarget hoverAt(double mouseX, double mouseY) {
        HoverTarget detail = detailTargetAt(mouseX, mouseY);
        if (detail != HoverTarget.NONE)
            return detail;
        TechEntry tech = queueEntryAt(mouseX, mouseY);
        if (tech == null)
            tech = nodeAt(mouseX, mouseY);
        if (tech == null)
            tech = listEntryAt(mouseX, mouseY);
        return tech == null ? HoverTarget.NONE : new HoverTarget(null, tech, null);
    }

    private HoverTarget detailTargetAt(double mouseX, double mouseY) {
        TechEntry entry = selectedEntry();
        if (entry == null)
            return HoverTarget.NONE;
        int viewTop = detailsRect.y() + HEADER_H + 2;
        int viewBottom = detailsRect.bottom() - 20;
        if (!isInDetailsView(mouseX, mouseY, viewTop, viewBottom))
            return HoverTarget.NONE;
        int x = detailsRect.x() + 6;
        int yOff = viewTop - viewState.detailsScroll;
        for (CostCell cell : detailsLayout.costCells) {
            if (new Rect(x + cell.x(), yOff + cell.y(), 16, 16).contains(mouseX, mouseY))
                return new HoverTarget(cell.entry().icon, null, null);
        }
        for (UnlockCell cell : detailsLayout.unlockCells) {
            if (new Rect(x + cell.x(), yOff + cell.y(), DETAIL_CELL, DETAIL_CELL).contains(mouseX, mouseY))
                return new HoverTarget(null, null, cell.entry());
        }
        return HoverTarget.NONE;
    }

    private boolean handleDetailsIconClick(double mouseX, double mouseY) {
        if (!CAAJEI.isAvailable())
            return false;
        HoverTarget target = detailTargetAt(mouseX, mouseY);
        if (target.unlock() != null) {
            openUnlock(target.unlock());
            return true;
        }
        if (target.icon() != null) {
            openIngredient(target.icon());
            return true;
        }
        return false;
    }

    private void select(ResourceLocation id) {
        viewState.autoSelectFromQueue = false;
        if (viewState.selected == null || !viewState.selected.equals(id)) {
            viewState.selected = id;
            viewState.detailsScroll = 0;
        }
        prepareView();
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (viewState.draggingTree && button == 0) {
            viewState.treeScrollX = viewState.treeDragStartPanX + (int) Math.round(mouseX - viewState.treeDragStartX);
            viewState.treeScrollY = viewState.treeDragStartPanY + (int) Math.round(mouseY - viewState.treeDragStartY);
            clampTreePan();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0)
            viewState.draggingTree = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void playButtonClick() {
        Minecraft.getInstance().getSoundManager().play(
            SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (detailsRect.contains(mouseX, mouseY)) {
            viewState.detailsScroll -= (int) Math.round(delta * 18.0D);
            prepareView();
            return true;
        }
        if (listRect.contains(mouseX, mouseY)) {
            viewState.listScroll -= (int) Math.round(delta * 18.0D);
            prepareView();
            return true;
        }
        if (treeInner().contains(mouseX, mouseY)) {
            if (hasShiftDown())
                viewState.treeScrollX += (int) Math.round(delta * 24.0D);
            else
                viewState.treeScrollY += (int) Math.round(delta * 24.0D);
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
        return viewState.selected == null ? null : byId.get(viewState.selected);
    }

    private List<TechEntry> displayEntries() {
        return presentation.entries;
    }

    @Nullable
    private ResearchViewModel.TechEntry nodeAt(double mouseX, double mouseY) {
        Rect inner = treeInner();
        if (!inner.contains(mouseX, mouseY))
            return null;
        if (renderTree == null)
            return null;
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
        double localY = mouseY - inner.y() - 2 + viewState.listScroll;
        if (localX < 0 || localY < 0)
            return null;
        int column = (int) (localX / (LIST_CELL + LIST_GAP));
        int row = (int) (localY / (LIST_CELL + LIST_GAP));
        if (column < 0 || column >= columns)
            return null;
        double inCellX = localX % (LIST_CELL + LIST_GAP);
        double inCellY = localY % (LIST_CELL + LIST_GAP);
        if (inCellX >= LIST_CELL || inCellY >= LIST_CELL)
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

}
