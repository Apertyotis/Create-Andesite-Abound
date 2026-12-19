package net.apertyotis.createandesiteabound.content.research.client;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Screen-local user interaction state. Research data and derived geometry live elsewhere. */
final class ResearchViewState {
    @Nullable ResourceLocation selected;
    int listScroll;
    int detailsScroll;
    int treeScrollX;
    int treeScrollY;
    boolean draggingTree;
    double treeDragStartX;
    double treeDragStartY;
    int treeDragStartPanX;
    int treeDragStartPanY;
    boolean autoSelectFromQueue = true;
}
