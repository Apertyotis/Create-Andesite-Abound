package net.apertyotis.createandesiteabound.content.research.client;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import java.util.*;

/** Pixel geometry derived from the layered technology graph; independent of screen state. */
final class ResearchTreeGeometry {
    static final int TREE_NODE_WIDTH = 36;
    static final int TREE_NODE_BAR = 9;
    static final int TREE_NODE_HEIGHT = TREE_NODE_WIDTH + TREE_NODE_BAR;
    private static final int TREE_H_GAP = 14;
    private static final int TREE_VIRTUAL_WIDTH = 6;
    private static final int TREE_SLIDE_MARGIN = 4;
    private static final double TREE_SNAP_DISTANCE = 6.0;
    private static final int TREE_V_GAP = 24;
    private static final int TREE_BUS_PAD = 5;
    private static final int TREE_BUS_STEP = 3;
    static final class RenderTree {
        final Map<TechTreeLayout.Node, Rect> rects = new IdentityHashMap<>();
        final List<TreeEdge> edges = new ArrayList<>();
        int contentW;
        int contentH;
    }

    record TreeEdge(int parentX, int parentBottomY, int childX, int childEndY, int busY,
                    boolean arrow, @Nullable ResourceLocation fromId, @Nullable ResourceLocation toId) {}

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
    static RenderTree build(TechTreeLayout layout) {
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
    private static double snapToLayer(
        List<TechTreeLayout.Node> referenceLayer, Map<TechTreeLayout.Node, Double> centerXd, double target
    ) {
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
    private static void positionTreeLayer(
        List<TechTreeLayout.Node> layer, Map<TechTreeLayout.Node, Double> desired,
        Map<TechTreeLayout.Node, Double> centerXd, int contentWidth, Map<TechTreeLayout.Node, Integer> widths
    ) {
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

    private static TechTreeLayout.Node find(Map<TechTreeLayout.Node, TechTreeLayout.Node> unionFind, TechTreeLayout.Node node) {
        TechTreeLayout.Node parent = unionFind.get(node);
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

    private static void union(Map<TechTreeLayout.Node, TechTreeLayout.Node> unionFind, TechTreeLayout.Node a, TechTreeLayout.Node b) {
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

}
