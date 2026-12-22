package net.apertyotis.createandesiteabound.content.ponder;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSetMultimap;
import com.simibubi.create.foundation.ponder.PonderChapter;
import com.simibubi.create.foundation.ponder.PonderRegistry;
import com.simibubi.create.foundation.ponder.PonderStoryBoardEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;

import java.util.List;

public final class PonderVisibility {
    public static volatile Rules rules = new Rules(ImmutableSet.of(), ImmutableSetMultimap.of());

    public static void reload() {
        PonderExclusionEvent event = new PonderExclusionEvent();
        MinecraftForge.EVENT_BUS.post(event);
        rules = event.build();
    }

    public static boolean hasScenes(ResourceLocation item) {
        List<PonderStoryBoardEntry> entries = PonderRegistry.ALL.get(item);
        Rules current = rules;
        if (entries == null || current.items.contains(item))
            return false;
        if (!current.scenes.containsKey(item))
            return !entries.isEmpty();
        return entries.stream().anyMatch(current::visible);
    }

    public static boolean hasScenes(PonderChapter chapter) {
        List<PonderStoryBoardEntry> entries = PonderRegistry.CHAPTERS.getStories(chapter);
        if (entries == null)
            return false;
        return entries.stream().anyMatch(rules::visible);
    }

    public record Rules(ImmutableSet<ResourceLocation> items, ImmutableSetMultimap<ResourceLocation, ResourceLocation> scenes) {
        public boolean visible(PonderStoryBoardEntry entry) {
            return !items.contains(entry.getComponent())
                && !scenes.containsEntry(entry.getComponent(), entry.getSchematicLocation());
        }
    }
}
