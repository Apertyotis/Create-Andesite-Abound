package net.apertyotis.createandesiteabound.content.research.data;

import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.*;

public class PlayerResearchData {
    public static final int QUEUE_MAX_SIZE = 7;

    final Map<ResourceLocation, ResearchProgress> research = new HashMap<>();
    final List<ResourceLocation> researchQueue = new ArrayList<>(QUEUE_MAX_SIZE);

    public boolean canPlayerResearch(Level level, ResourceLocation id) {
        TechTreeManager.Node node = TechTreeManager.getTechNode(level, id);
        if (node == null)
            return false;
        if (node.recipe.special)
            return false;
        for (TechTreeManager.Node parent: node.parents) {
            ResearchProgress progress = research.get(parent.recipe.id);
            if (progress == null || !progress.isComplete())
                if (!researchQueueContains(parent.recipe.id))
                    return false;
        }
        return true;
    }

    public ResourceLocation getIncompleteResearchAndStart(Level level) {
        var it = researchQueue.iterator();
        while (it.hasNext()) {
            ResourceLocation id= it.next();
            ResearchProgress progress = research.get(id);
            if (progress != null && progress.isComplete()) {
                it.remove();
                setDirty(level);
            } else {
                startResearch(level, id);
                return id;
            }
        }
        return null;
    }

    private void startResearch(Level level, ResourceLocation id) {
        TechTreeManager.Node node = TechTreeManager.getTechNode(level, id);
        if (node != null) {
            ResearchProgress progress = research.get(id);
            if (progress == null) {
                progress = ResearchProgress.create(node.recipe);
                research.put(id, progress);
                setDirty(level);
            }
        }
    }

    public Map<ResourceLocation, ResearchProgress> getResearches() {
        return research;
    }

    public List<ResourceLocation> getResearchQueue() {
        return researchQueue;
    }

    public boolean researchQueueAdd(Level level, ResourceLocation id) {
        if (researchQueue.size() >= QUEUE_MAX_SIZE || researchQueueContains(id))
            return false;
        researchQueue.add(id);
        setDirty(level);
        return true;
    }

    public void researchQueueRemove(Level level, ResourceLocation id) {
        for (int i = 0; i < researchQueue.size(); i++) {
            if (researchQueue.get(i).equals(id)) {
                researchQueueRemove(level, i);
                return;
            }
        }
    }

    public void researchQueueRemove(Level level, int index) {
        if (index < 0 || index >= researchQueue.size())
            return;
        researchQueue.remove(index);
        while (index < researchQueue.size()) {
            if (canPlayerResearch(level, researchQueue.get(index))) {
                index++;
            } else {
                researchQueue.remove(index);
            }
        }
        setDirty(level);
    }

    public boolean researchQueueContains(ResourceLocation id) {
        for (ResourceLocation id2: researchQueue)
            if (id.equals(id2))
                return true;
        return false;
    }

    public void validate(Level level) {
        var it1 = research.entrySet().iterator();
        while (it1.hasNext()) {
            ResourceLocation id = it1.next().getKey();
            if (!TechTreeManager.isValidTech(level, id)) {
                it1.remove();
                setDirty(level);
            }
        }
        var it2 = researchQueue.iterator();
        while (it2.hasNext()) {
            ResourceLocation id = it2.next();
            if (!TechTreeManager.isValidTech(level, id)) {
                it2.remove();
                setDirty(level);
            }
        }
    }

    @SuppressWarnings("removal")
    public static PlayerResearchData deserialize(Level level, CompoundTag compoundTag) {
        PlayerResearchData data = new PlayerResearchData();
        ListTag list1 = compoundTag.getList("Data", Tag.TAG_COMPOUND);
        for (Tag tag: list1) {
            ResourceLocation id = new ResourceLocation(((CompoundTag) tag).getString("Id"));
            TechTreeManager.Node node = TechTreeManager.getTechNode(level, id);
            if (node != null) {
                ResearchProgress progress = ResearchProgress.deserialize((CompoundTag) tag, node.recipe);
                data.research.put(id, progress);
            }
        }
        ListTag list2 = compoundTag.getList("Queue", Tag.TAG_STRING);
        for (Tag tag: list2) {
            data.researchQueue.add(new ResourceLocation(tag.getAsString()));
        }
        return data;
    }

    public static PlayerResearchData deserialize(FriendlyByteBuf buf) {
        PlayerResearchData data = new PlayerResearchData();
        int size = buf.readVarInt();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            ResearchProgress progress = ResearchProgress.deserialize(buf);
            data.research.put(id, progress);
        }
        size = buf.readVarInt();
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buf.readResourceLocation();
            data.researchQueue.add(id);
        }
        return data;
    }

    public CompoundTag serialize(CompoundTag tag) {
        ListTag list1 = new ListTag();
        for (var entry: research.entrySet()) {
            CompoundTag researchTag = entry.getValue().serialize(new CompoundTag());
            researchTag.putString("Id", entry.getKey().toString());
            list1.add(researchTag);
        }
        tag.put("Data", list1);
        ListTag list2 = new ListTag();
        for (ResourceLocation id: researchQueue) {
            list2.add(StringTag.valueOf(id.toString()));
        }
        tag.put("Queue", list2);
        return tag;
    }

    public void serialize(FriendlyByteBuf buf) {
        buf.writeVarInt(research.size());
        for (var entry: research.entrySet()) {
            buf.writeResourceLocation(entry.getKey());
            entry.getValue().serialize(buf);
        }
        buf.writeVarInt(researchQueue.size());
        for (ResourceLocation id: researchQueue) {
            buf.writeResourceLocation(id);
        }
    }

    public void setDirty(Level level) {
        ResearchData data = ResearchData.get(level);
        if (data != null)
            data.setDirty();
    }
}
