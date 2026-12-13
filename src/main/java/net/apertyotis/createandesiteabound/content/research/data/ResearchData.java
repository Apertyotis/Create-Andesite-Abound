package net.apertyotis.createandesiteabound.content.research.data;

import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.content.research.network.ResearchQueueAddPacket;
import net.apertyotis.createandesiteabound.content.research.network.ResearchQueueRemovePacket;
import net.apertyotis.createandesiteabound.content.research.network.SyncResearchDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@Mod.EventBusSubscriber(modid = MOD_ID, value = Dist.DEDICATED_SERVER)
public class ResearchData extends SavedData {
    public static final String SAVED_DATA_NAME = "caa_research";

    private static final ResearchData SERVER_INSTANCE = new ResearchData();
    private static final ResearchData CLIENT_INSTANCE = new ResearchData();
    private static boolean needsValidation = true;

    private final Map<UUID, PlayerResearchData> allPlayerResearchData = new HashMap<>();

    private ResearchData() {}

    public static ResearchData get(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            DimensionDataStorage storage = serverLevel.getDataStorage();
            ResearchData data = storage.computeIfAbsent(
                nbt -> ResearchData.load(level, nbt), () -> SERVER_INSTANCE, SAVED_DATA_NAME);
            data.validate(level);
            return data;
        } else {
            return CLIENT_INSTANCE;
        }
    }

    @SubscribeEvent
    public static void playerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player instanceof ServerPlayer serverPlayer) {
            PlayerResearchData data = getPlayerData(player.level(), player.getUUID());
            if (data != null)
                AllPackets.getChannel().send(PacketDistributor.PLAYER.with(() -> serverPlayer),
                    new SyncResearchDataPacket(data));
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

    public static void sendResearchQueueAdd(ResourceLocation id) {
        Level level = Minecraft.getInstance().level;
        Player player = Minecraft.getInstance().player;
        if (level == null || player == null)
            return;
        PlayerResearchData data = CLIENT_INSTANCE.allPlayerResearchData.computeIfAbsent(
            player.getUUID(), k -> new PlayerResearchData());
        data.researchQueueAdd(level, id);
        AllPackets.getChannel().sendToServer(new ResearchQueueAddPacket(id));
    }

    public static void sendResearchQueueRemove(ResourceLocation id) {
        Level level = Minecraft.getInstance().level;
        Player player = Minecraft.getInstance().player;
        if (level == null || player == null)
            return;
        PlayerResearchData data = CLIENT_INSTANCE.allPlayerResearchData.get(player.getUUID());
        if (data != null)
            data.researchQueueRemove(level, id);
        AllPackets.getChannel().sendToServer(new ResearchQueueRemovePacket(id));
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

    public static void acceptClientReplica(UUID id, PlayerResearchData data) {
        CLIENT_INSTANCE.allPlayerResearchData.put(id, data);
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
        ResearchData researchData = level instanceof ServerLevel ? SERVER_INSTANCE : CLIENT_INSTANCE;
        researchData.allPlayerResearchData.clear();
        for (Tag tag: list) {
            UUID id = ((CompoundTag) tag).getUUID("Owner");
            PlayerResearchData data = PlayerResearchData.deserialize(level, (CompoundTag) tag);
            researchData.allPlayerResearchData.put(id, data);
        }
        return researchData;
    }
}
