package net.apertyotis.createandesiteabound.content.research.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public class PlayerResearchData {
    final Map<ResourceLocation, ResearchProgress> research = new HashMap<>();

    public boolean startResearch(ResourceLocation id) {
        TechTreeManager.Node node = TechTreeManager.INSTANCE.getTechNode(id);
        if (node != null) {
            ResearchProgress progress = ResearchProgress.create(node.recipe);
            research.put(id, progress);
            setDirty();
            return true;
        } else if (research.remove(id) != null) {
            setDirty();
            return false;
        }
        return false;
    }

    @SuppressWarnings("removal")
    public static PlayerResearchData deserialize(CompoundTag compoundTag) {
        PlayerResearchData data = new PlayerResearchData();
        ListTag list = compoundTag.getList("Data", Tag.TAG_COMPOUND);
        for (Tag tag: list) {
            ResourceLocation id = new ResourceLocation(((CompoundTag) tag).getString("id"));
            TechTreeManager.Node node = TechTreeManager.INSTANCE.getTechNode(id);
            if (node != null) {
                ResearchProgress progress = ResearchProgress.deserialize((CompoundTag) tag, node.recipe);
                data.research.put(id, progress);
            }
        }
        return data;
    }

    public CompoundTag serialize(CompoundTag tag) {
        ListTag list = new ListTag();
        for (var entry: research.entrySet()) {
            CompoundTag researchTag = entry.getValue().serialize(new CompoundTag());
            tag.putString("id", entry.getKey().toString());
            list.add(researchTag);
        }
        tag.put("Data", list);
        return tag;
    }

    public void setDirty() {
        ResearchData data = ResearchData.get();
        if (data != null)
            data.setDirty();
    }
}
