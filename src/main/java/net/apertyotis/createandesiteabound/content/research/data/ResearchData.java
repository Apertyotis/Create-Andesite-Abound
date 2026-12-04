package net.apertyotis.createandesiteabound.content.research.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ResearchData extends SavedData {
    public static final String SAVED_DATA_NAME = "caa_research";

    private final Map<UUID, PlayerResearchData> allPlayerResearchData = new HashMap<>();
    private static boolean needsValidation = false;

    public static ResearchData get(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            DimensionDataStorage storage = serverLevel.getDataStorage();
            ResearchData data = storage.computeIfAbsent(nbt -> ResearchData.load(level, nbt), ResearchData::new, SAVED_DATA_NAME);
            data.validate(level);
            return data;
        } else {
            return null;
        }
    }

    public static PlayerResearchData getPlayerData(Level level, UUID player) {
        if (player == null)
            return null;
        ResearchData data = get(level);
        if (data == null)
            return null;
        return data.allPlayerResearchData.get(player);
    }

    public static PlayerResearchData getOrCreatePlayerData(Level level, UUID player) {
        if (player == null)
            return null;
        ResearchData data = get(level);
        if (data == null)
            return null;
        return data.allPlayerResearchData.computeIfAbsent(player, k -> new PlayerResearchData());
    }

    public static ResearchProgress getProgress(Level level, UUID player, ResourceLocation id) {
        PlayerResearchData playerData = getPlayerData(level, player);
        if (playerData == null)
            return ResearchProgress.DUMMY;
        ResearchProgress progress = playerData.research.get(id);
        if (progress == null)
            return ResearchProgress.DUMMY;
        return progress;
    }

    public static boolean isResearchComplete(Level level, UUID player, ResourceLocation id) {
        return getProgress(level, player, id).isComplete();
    }

    public static void setResearchComplete(Level level, UUID player, ResourceLocation id, boolean complete) {
        PlayerResearchData playerData = getOrCreatePlayerData(level, player);
        if (playerData == null)
            return;
        if (complete)
            playerData.research.put(id, ResearchProgress.COMPLETE);
        else
            playerData.research.remove(id);
        playerData.setDirty(level);
    }

    public static boolean canPlayerResearch(Level level, UUID player, ResourceLocation id) {
        PlayerResearchData playerData = getOrCreatePlayerData(level, player);
        if (playerData == null)
            return false;
        return playerData.canPlayerResearch(level, id);
    }

    public static boolean isResearchTarget(Level level, UUID player, ResourceLocation id) {
        PlayerResearchData data = getPlayerData(level, player);
        if (data == null || data.researchQueue.isEmpty())
            return false;
        return data.researchQueue.get(0).equals(id);
    }

    public static boolean canExecuteRecipe(Level level, UUID player, ResourceLocation id) {
        ResourceLocation techId = TechTreeManager.belongsToWhichResearch(level, id);
        if (techId == null)
            return true;
        return isResearchComplete(level, player, techId);
    }

    public static void onReload() {
        needsValidation = true;
    }

    public void validate(Level level) {
        if (!needsValidation)
            return;
        needsValidation = false;
        for (PlayerResearchData data: allPlayerResearchData.values()) {
            data.validate(level);
        }
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        ListTag list = new ListTag();
        for (var entry: allPlayerResearchData.entrySet()) {
            CompoundTag researchTag = entry.getValue().serialize(new CompoundTag());
            researchTag.putUUID("Owner", entry.getKey());
            list.add(researchTag);
        }
        tag.put("Data", list);
        return tag;
    }

    public static ResearchData load(Level level, CompoundTag compoundTag) {
        ListTag list = compoundTag.getList("Data", Tag.TAG_COMPOUND);
        ResearchData researchData = new ResearchData();
        for (Tag tag: list) {
            UUID id = ((CompoundTag) tag).getUUID("Owner");
            PlayerResearchData data = PlayerResearchData.deserialize(level, (CompoundTag) tag);
            researchData.allPlayerResearchData.put(id, data);
        }
        return researchData;
    }
}
