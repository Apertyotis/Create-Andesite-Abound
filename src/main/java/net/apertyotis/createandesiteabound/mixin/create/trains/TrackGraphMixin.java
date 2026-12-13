package net.apertyotis.createandesiteabound.mixin.create.trains;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.graph.TrackNodeLocation;
import com.simibubi.create.foundation.utility.Pair;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.*;


@Mixin(value = TrackGraph.class, remap = false)
public abstract class TrackGraphMixin {
    @Shadow
    Map<TrackNodeLocation, TrackNode> nodes;

    @Shadow
    public abstract TrackNode locateNode(TrackNodeLocation position);

    @Shadow
    public abstract Map<TrackNode, TrackEdge> getConnectionsFrom(TrackNode node);

    @Shadow
    public abstract void transfer(LevelAccessor level, TrackNode node, TrackGraph target);

    @WrapMethod(method = "findDisconnectedGraphs")
    private Set<TrackGraph> redirectFind(LevelAccessor level, Map<Integer, Pair<Integer, UUID>> splitSubGraphs, Operation<Set<TrackGraph>> original) {
        Set<TrackGraph> discovered = new HashSet<>();
        Set<TrackNodeLocation> vertices = new HashSet<>(nodes.keySet());
        Deque<TrackNodeLocation> frontier = new ArrayDeque<>();
        TrackGraph target = null;
        while (!vertices.isEmpty()) {
            if (target != null)
                discovered.add(target);

            TrackNodeLocation start = vertices.iterator().next();
            vertices.remove(start);
            frontier.add(start);
            while (!frontier.isEmpty()) {
                TrackNodeLocation current = frontier.poll();
                TrackNode currentNode = locateNode(current);

                Map<TrackNode, TrackEdge> connections = getConnectionsFrom(currentNode);
                for (TrackNode connected : connections.keySet())
                    if (vertices.remove(connected.getLocation()))
                        frontier.add(connected.getLocation());

                if (target != null) {
                    if (splitSubGraphs != null && splitSubGraphs.containsKey(currentNode.getNetId())) {
                        Pair<Integer, UUID> ids = splitSubGraphs.get(currentNode.getNetId());
                        target.setId(ids.getSecond());
                        target.setNetId(ids.getFirst());
                    }
                    transfer(level, currentNode, target);
                }
            }
            target = new TrackGraph();
        }

        return discovered;
    }
}
