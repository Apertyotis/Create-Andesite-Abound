package net.apertyotis.createandesiteabound.content.research.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraftforge.fml.util.thread.SidedThreadGroups;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ResearchData extends SavedData {
    public static final String SAVED_DATA_NAME = "caa_research";

    private final Map<UUID, PlayerResearchData> allPlayerResearchData = new HashMap<>();
    private static boolean needsValidation = false;

    public static ResearchData get() {
        if (Thread.currentThread().getThreadGroup() == SidedThreadGroups.SERVER) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                DimensionDataStorage storage = server.overworld().getDataStorage();
                ResearchData data = storage.computeIfAbsent(ResearchData::load, ResearchData::new, SAVED_DATA_NAME);
                data.validate();
                return data;
            }
        }
        return null;
    }

    public static PlayerResearchData getPlayerData(UUID player) {
        if (player == null)
            return null;
        ResearchData data = get();
        if (data == null)
            return null;
        return data.allPlayerResearchData.get(player);
    }

    public static PlayerResearchData getOrCreatePlayerData(UUID player) {
        if (player == null)
            return null;
        ResearchData data = get();
        if (data == null)
            return null;
        PlayerResearchData playerData = data.allPlayerResearchData.get(player);
        if (playerData == null) {
            data.allPlayerResearchData.put(player, new PlayerResearchData());
            data.setDirty();
        }
        return playerData;
    }

    public static ResearchProgress getProgress(UUID player, ResourceLocation id) {
        PlayerResearchData playerData = getPlayerData(player);
        if (playerData == null)
            return ResearchProgress.DUMMY;
        ResearchProgress progress = playerData.research.get(id);
        if (progress == null)
            return ResearchProgress.DUMMY;
        return progress;
    }

    public static boolean isResearchComplete(UUID player, ResourceLocation id) {
        return getProgress(player, id).isComplete();
    }

    public static boolean canPlayerResearch(UUID player, ResourceLocation id) {
        PlayerResearchData playerData = getPlayerData(player);
        if (playerData == null)
            return false;
        return playerData.canPlayerResearch(id);
    }

    public static boolean canExecuteRecipe(UUID player, ResourceLocation id) {
        if (!TechTreeManager.INSTANCE.isValidTech(id))
            return false;
        return isResearchComplete(player, id);
    }

    public static void onReload() {
        needsValidation = true;
    }

    public void validate() {
        if (!needsValidation)
            return;
        needsValidation = false;
        for (PlayerResearchData data: allPlayerResearchData.values()) {
            data.validate();
        }
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag) {
        ListTag list = new ListTag();
        for (var entry: allPlayerResearchData.entrySet()) {
            CompoundTag researchTag = entry.getValue().serialize(new CompoundTag());
            researchTag.putUUID("Id", entry.getKey());
            list.add(researchTag);
        }
        tag.put("Data", list);
        return tag;
    }

    public static ResearchData load(CompoundTag compoundTag) {
        ListTag list = compoundTag.getList("Data", Tag.TAG_COMPOUND);
        ResearchData researchData = new ResearchData();
        for (Tag tag: list) {
            UUID id = ((CompoundTag) tag).getUUID("Id");
            PlayerResearchData data = PlayerResearchData.deserialize((CompoundTag) tag);
            researchData.allPlayerResearchData.put(id, data);
        }
        return researchData;
    }
}
