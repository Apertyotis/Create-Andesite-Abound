package net.apertyotis.createandesiteabound.content.research.client;

import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.minecraft.client.Minecraft;

import java.util.*;

public class TechTreeLayout {

    private static final List<TechTreeLayout> TREES = new ArrayList<>();
    private static final Map<TechTreeManager.Node, TechTreeLayout> TECH_NODE2LAYOUT = new IdentityHashMap<>();
    private static final Map<TechTreeManager.Node, Node> TECH_NODE2VIEW_NODE = new IdentityHashMap<>();
    private static boolean dirty = true;
    private static long revision;

    public static long revision() {
        return revision;
    }

    public List<List<Node>> layers;

    private float[] weights;

    public static void setDirty() {
        revision++;
        dirty = true;
    }

    public static List<TechTreeLayout> getTrees() {
        resolve();
        return TREES;
    }

    public static TechTreeLayout getTreeByTechNode(TechTreeManager.Node node) {
        resolve();
        return TECH_NODE2LAYOUT.get(node);
    }

    public static Node getViewNodeByTechNode(TechTreeManager.Node node) {
        resolve();
        return TECH_NODE2VIEW_NODE.get(node);
    }

    public static Map<TechTreeManager.Node, Node> getNodesMap() {
        resolve();
        return TECH_NODE2VIEW_NODE;
    }

    public static class Node {
        public TechTreeManager.Node inner;
        public int rank;
        public int index;
        public List<Node> parents = new ArrayList<>();
        public List<Node> children = new ArrayList<>();

        private int barycenter;

        public boolean isVirtual() {return inner == null;}
    }

    private static void resolve() {
        if (!dirty || Minecraft.getInstance().level == null)
            return;
        dirty = false;
        TREES.clear();
        TECH_NODE2LAYOUT.clear();
        TECH_NODE2VIEW_NODE.clear();
        List<TechTreeManager.Node> nodes = new ArrayList<>(TechTreeManager.getNodes(Minecraft.getInstance().level));
        Map<TechTreeManager.Node, TechTreeManager.Node> node2root = new IdentityHashMap<>();
        Map<TechTreeManager.Node, List<TechTreeManager.Node>> root2list = new IdentityHashMap<>();

        nodes.sort(Comparator.comparing(node -> node.recipe.id));
        for (TechTreeManager.Node node: nodes) {
            if (node2root.containsKey(node))
                continue;
            List<TechTreeManager.Node> list = new ArrayList<>();
            Deque<TechTreeManager.Node> deque = new ArrayDeque<>();
            deque.add(node);
            while (!deque.isEmpty()) {
                TechTreeManager.Node current = deque.poll();
                if (node2root.containsKey(current))
                    continue;
                node2root.put(current, node);
                list.add(current);
                deque.addAll(current.parents);
                deque.addAll(current.children);
            }
            root2list.put(node, list);
        }
        for (List<TechTreeManager.Node> list: root2list.values()) {
            TechTreeLayout layout = new TechTreeLayout(list);
            TREES.add(layout);
            for (TechTreeManager.Node node: list) {
                TECH_NODE2LAYOUT.put(node, layout);
            }
            for (List<Node> layer: layout.layers) {
                for (Node node: layer) {
                    if (!node.isVirtual())
                        TECH_NODE2VIEW_NODE.put(node.inner, node);
                }
            }
        }
    }

    private TechTreeLayout(List<TechTreeManager.Node> nodes) {
        try {
            makeLayers(nodes);
        } catch (StackOverflowError e) {
            throw new IllegalStateException("Cannot render the tech tree. A loop is found!");
        }
        calcLayerWeight();
        randomize();
        barycenterSweep();
        adjacentTransposition();
    }

    // 最长路径分层
    private void makeLayers(List<TechTreeManager.Node> nodes) {
        Map<TechTreeManager.Node, Integer> ranks = new IdentityHashMap<>();
        int maxRank = 0;
        for (TechTreeManager.Node node: nodes)
            maxRank = Math.max(maxRank, calcRank(ranks, node));
        layers = new ArrayList<>(maxRank + 1);
        for (int i = 0; i <= maxRank; i++) {
            layers.add(new ArrayList<>());
        }

        Map<TechTreeManager.Node, Node> techNode2viewNode = new IdentityHashMap<>();
        for (var entry: ranks.entrySet()) {
            Node viewNode = new Node();
            List<Node> layer = layers.get(entry.getValue());
            viewNode.rank = entry.getValue();
            viewNode.index = layer.size();
            layer.add(viewNode);
            viewNode.inner = entry.getKey();
            techNode2viewNode.put(entry.getKey(), viewNode);
        }

        connectLayers(techNode2viewNode);
    }

    // 根节点深度为 0，其余节点深度为 max(parent.rank) + 1
    private int calcRank(Map<TechTreeManager.Node, Integer> ranks, TechTreeManager.Node node) {
        Integer currentRank = ranks.get(node);
        if (currentRank != null)
            return currentRank;
        if (node.parents.isEmpty()) {
            ranks.put(node, 0);
            return 0;
        } else {
            int max = 0;
            for (TechTreeManager.Node parent: node.parents) {
                Integer parentRank = ranks.get(parent);
                if (parentRank == null)
                    parentRank = calcRank(ranks, parent);
                max = Math.max(max, parentRank);
            }
            ranks.put(node, max + 1);
            return max + 1;
        }
    }

    // 连接各层，跨层边插入虚拟节点拆分为多个短边
    private void connectLayers(Map<TechTreeManager.Node, Node> techNode2viewNode) {
        // 尽可能下移所有节点，减少跨层边长度
        for (int i = layers.size() - 2; i >= 0; i--) {
            List<Node> layer = layers.get(i);
            for (int j = 0; j < layer.size(); j++) {
                Node node = layer.get(j);
                if (node.inner.children.isEmpty())
                    continue;
                int rank = Integer.MAX_VALUE;
                for (TechTreeManager.Node child: node.inner.children)
                    rank = Math.min(rank, techNode2viewNode.get(child).rank);
                rank--;
                if (rank > node.rank) {
                    // noinspection SuspiciousListRemoveInLoop
                    layer.remove(j);
                    for (int k = j; k < layer.size(); k++)
                        layer.get(k).index = k;
                    List<Node> newLayer = layers.get(rank);
                    node.rank = rank;
                    node.index = newLayer.size();
                    newLayer.add(node);
                }
            }
        }

        // 连接各层，插入虚拟节点
        for (Node node: techNode2viewNode.values()) {
            for (TechTreeManager.Node child: node.inner.children) {
                Node viewChild = techNode2viewNode.get(child);
                if (node.rank + 1 == viewChild.rank) {
                    node.children.add(viewChild);
                    viewChild.parents.add(node);
                } else if (node.rank + 1 < viewChild.rank) {
                    Node previous = node;
                    for (int r = node.rank + 1; r < viewChild.rank; r++) {
                        Node dummy = new Node();
                        dummy.rank = r;
                        List<Node> layer = layers.get(r);
                        dummy.index = layer.size();
                        layer.add(dummy);
                        previous.children.add(dummy);
                        dummy.parents.add(previous);
                        previous = dummy;
                    }
                    previous.children.add(viewChild);
                    viewChild.parents.add(previous);
                }
            }
        }
    }

    // 随机排序各层
    private void randomize() {
        Random r = new Random(AllConfigs.CLIENT.RESEARCH_ORDER_MAGIC_NUMBER.get());
        for (List<Node> layer: layers) {
            Collections.shuffle(layer, r);
        }
        correctNodesIndex();
    }

    // 统计每层节点总权重，普通节点权重为 1，虚拟节点为 0.2，用于后续估算边长度
    private void calcLayerWeight() {
        weights = new float[layers.size()];
        for (int i = 0; i < layers.size(); i++) {
            List<Node> layer = layers.get(i);
            for (Node node: layer) {
                weights[i] += node.isVirtual() ? .2f : 1;
            }
        }
    }

    private void barycenterSweep() {
        int oldCount = calcTotalCross();
        while (true) {
            for (int i = 1; i < layers.size(); i++)
                barycenterSweepLayer(i, true);
            for (int i = layers.size() - 2; i >= 0; i--)
                barycenterSweepLayer(i, false);

            int newCount = calcTotalCross();
            if (newCount < oldCount) {
                applyLayerReorder();
                oldCount = newCount;
            } else if (newCount == oldCount) {
                break;
            } else {
                correctNodesIndex();
                break;
            }
        }
    }

    private void barycenterSweepLayer(int index, boolean down) {
        List<Node> layer = new ArrayList<>(layers.get(index));
        for (Node node: layer) {
            node.barycenter = 0;
            for (Node neighbor: down ? node.parents : node.children) {
                node.barycenter += neighbor.index;
            }
        }
        layer.sort(Comparator.comparingInt(n -> n.barycenter));
        for (int i = layer.size() - 1; i >= 0; i--) {
            layer.get(i).index = i;
        }
    }

    private void applyLayerReorder() {
        for (List<Node> layer: layers) {
            for (int i = layer.size() - 1; i >= 0; i--) {
                Node current = layer.get(i);
                if (current.index == i)
                    continue;
                do {
                    Node next = layer.get(current.index);
                    layer.set(current.index, current);
                    current = next;
                } while (current.index != i);
                layer.set(i, current);
            }
        }
    }

    private void correctNodesIndex() {
        for (List<Node> layer: layers) {
            for (int i = layer.size() - 1; i >= 0; i--) {
                layer.get(i).index = i;
            }
        }
    }

    // 计算图的总交叉数
    private int calcTotalCross() {
        int total = 0;
        for (int i = layers.size() - 2; i >= 0; i--)
            total += calcLayersCross(i);
        return total;
    }

    // 计算当前层和下一层之间的交叉数
    private int calcLayersCross(int index) {
        if (index < 0 || index >= layers.size() - 1)
            return 0;
        int total = 0;
        List<Node> layer = layers.get(index);
        for (int i = layer.size() - 1; i > 0; i--) {
            Node node1 = layer.get(i);
            for (int j = i - 1; j >= 0; j--) {
                Node node2 = layer.get(j);
                total += calcNodeCross(node1, node2);
            }
        }
        return total;
    }

    // 计算两个起点边的交叉数
    private int calcNodeCross(Node node1, Node node2) {
        int total = 0;
        // 重心优化期间，修改了 index 用于计算新的交叉数
        // 也就是说，此时 node 实际顺序并未变化，不能因为遍历顺序先后而假定 x = true
        boolean x = node1.index > node2.index;
        for (Node a: node1.children) {
            for (Node b: node2.children) {
                if (x && a.index < b.index)
                    total++;
                else if (!x && a.index > b.index)
                    total++;
            }
        }
        return total;
    }

    private void adjacentTransposition() {
        boolean changed = false;
        for (int i = 0; i < layers.size(); i++) {
            List<Node> layer = layers.get(i);
            int oldCount = calcLayersCross(i - 1) + calcLayersCross(i);
            for (int j = 0; j < layer.size() - 1; j++) {
                Node a = layer.get(j);
                Node b = layer.get(j + 1);
                swapIndex(a, b);
                int newCount = calcLayersCross(i - 1) + calcLayersCross(i);
                if (newCount < oldCount) {
                    oldCount = newCount;
                    changed = true;
                } else {
                    float newCost = calcEdgeCost(a) + calcEdgeCost(b);
                    swapIndex(a, b);
                    float oldCost = calcEdgeCost(a) + calcEdgeCost(b);
                    if (newCost < oldCost) {
                        changed = true;
                        swapIndex(a, b);
                    }
                }
            }
        }
        if (changed)
            applyLayerReorder();
    }

    private void swapIndex(Node a, Node b) {
        b.index ^= a.index;
        a.index ^= b.index;
        b.index ^= a.index;
    }

    // 估算节点所有出边（或所有边）的长度
    private float calcEdgeCost(Node node) {
        float cost = 0;
        float pos1 = 0;
        for (Node sibling: layers.get(node.rank)) {
            if (sibling.index < node.index)
                pos1 += sibling.isVirtual() ? .2f : 1;
        }
        pos1 += node.isVirtual() ? .1f : .5f;
        pos1 /= weights[node.rank];

        if (!node.parents.isEmpty()) {
            float pos2 = 0;
            for (Node parent: node.parents) {
                float w = parent.isVirtual() ? .1f : .5f;
                pos2 += w;
                cost += Math.abs(pos1 - pos2 / weights[node.rank - 1]);
                pos2 += w;
            }
        }

        if (!node.children.isEmpty()) {
            float pos2 = 0;
            for (Node child: node.children) {
                float w = child.isVirtual() ? .1f : .5f;
                pos2 += w;
                cost += Math.abs(pos1 - pos2 / weights[node.rank + 1]);
                pos2 += w;
            }
        }

        return cost;
    }
}
