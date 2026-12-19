package net.apertyotis.createandesiteabound.content.research.client;

import net.apertyotis.createandesiteabound.content.research.client.ResearchViewModel.CostEntry;
import net.apertyotis.createandesiteabound.content.research.client.ResearchViewModel.TechEntry;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.*;

/** A single presentation snapshot shared by drawing and hit testing on the client thread. */
final class ResearchPresentation {
    private record Status(Util.State state, float progress, int submittedTime, Map<CostEntry, Integer> costs) {}

    final List<ResourceLocation> queue;
    final List<TechEntry> entries;
    private final Map<ResourceLocation, Status> statuses;

    private ResearchPresentation(List<ResourceLocation> queue, List<TechEntry> entries, Map<ResourceLocation, Status> statuses) {
        this.queue = List.copyOf(queue);
        this.entries = List.copyOf(entries);
        this.statuses = Map.copyOf(statuses);
    }

    static ResearchPresentation capture(Level level, Collection<TechEntry> definitions) {
        Map<ResourceLocation, Status> statuses = new HashMap<>();
        for (TechEntry entry : definitions) {
            Map<CostEntry, Integer> costs = new HashMap<>();
            for (CostEntry cost : entry.costs)
                costs.put(cost, Util.getSubmitted(level, entry.id, cost));
            statuses.put(entry.id, new Status(Util.getState(level, entry.node),
                Util.getProgressFraction(level, entry.id),
                Util.getSubmittedTime(level, entry.id, entry.recipe.duration), Map.copyOf(costs)));
        }
        List<TechEntry> ordered = new ArrayList<>(definitions);
        ordered.sort(Comparator.comparingInt((TechEntry entry) -> rank(statuses.get(entry.id).state()))
            .thenComparing(entry -> entry.title.getString().toLowerCase(Locale.ROOT))
            .thenComparing(entry -> entry.id));
        return new ResearchPresentation(Util.getQueue(level), ordered, statuses);
    }

    Util.State state(TechEntry entry) {
        return statuses.get(entry.id).state();

    }
    float progress(TechEntry entry) {
        return statuses.get(entry.id).progress();
    }

    int submittedTime(TechEntry entry) {
        return statuses.get(entry.id).submittedTime();
    }

    int submitted(TechEntry entry, CostEntry cost) {
        return statuses.get(entry.id).costs().get(cost);
    }

    boolean isQueued(ResourceLocation id) {
        return queue.contains(id);
    }

    boolean canAdd(TechEntry entry) {
        return !entry.recipe.special && state(entry) == Util.State.AVAILABLE
            && !isQueued(entry.id) && queue.size() < PlayerResearchData.QUEUE_MAX_SIZE;
    }

    private static int rank(Util.State state) {
        return switch (state) {
            case AVAILABLE -> 0;
            case IN_PROGRESS -> 1;
            case LOCKED -> 2;
            case RESEARCHED -> 3;
        };
    }
}
