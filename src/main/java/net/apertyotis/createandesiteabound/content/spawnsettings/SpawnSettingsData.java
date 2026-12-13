package net.apertyotis.createandesiteabound.content.spawnsettings;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class SpawnSettingsData extends SavedData {
    public static final String SAVED_DATA_NAME = "spawn_settings";

    boolean allLocked = false;
    final Map<ResourceKey<Level>, Setting> settings = new HashMap<>();

    public enum Type {
        ALL_ALLOWED, ONLY_ENEMIES, ONLY_FRIENDLIES, ALL_DENIED
    }

    public static class Setting {
        boolean locked = false;
        Type type = Type.ALL_ALLOWED;
    }

    public static Map<ResourceKey<Level>, Setting> getSettings(ServerLevel level) {
        return get(level).settings;
    }

    public static boolean isAllLocked(ServerLevel level) {
        return get(level).allLocked;
    }

    public static void setAllLocked(ServerLevel level, boolean allLocked) {
        SpawnSettingsData data = get(level);
        data.allLocked = allLocked;
        data.setDirty();
    }

    public static boolean isLocked(ServerLevel level) {
        Setting setting = get(level).settings.get(level.dimension());
        return setting != null && setting.locked;
    }

    public static void set(ServerLevel level, Type type) {
        SpawnSettingsData data = get(level);
        Setting setting = data.settings.computeIfAbsent(level.dimension(), k -> new Setting());
        setting.type = type;
        data.setDirty();
    }

    public static void set(ServerLevel level, boolean locked) {
        SpawnSettingsData data = get(level);
        Setting setting = data.settings.computeIfAbsent(level.dimension(), k -> new Setting());
        setting.locked = locked;
        data.setDirty();
    }

    public static boolean canMobSpawn(ServerLevel level, boolean isEnemy) {
        Setting setting = get(level).settings.get(level.dimension());
        Type type = setting == null ? Type.ALL_ALLOWED : setting.type;
        return switch (type) {
            case ALL_ALLOWED -> true;
            case ONLY_ENEMIES -> isEnemy;
            case ONLY_FRIENDLIES -> !isEnemy;
            case ALL_DENIED -> false;
        };
    }

    public static SpawnSettingsData get(ServerLevel level) {
        return level.getDataStorage()
            .computeIfAbsent(SpawnSettingsData::load, SpawnSettingsData::new, SAVED_DATA_NAME);
    }

    public static SpawnSettingsData load(CompoundTag compoundTag) {
        SpawnSettingsData data = new SpawnSettingsData();
        data.allLocked = compoundTag.getBoolean("AllLocked");
        for (Tag tag: compoundTag.getList("Settings", Tag.TAG_COMPOUND)) {
            CompoundTag settingTag = (CompoundTag) tag;
            Setting setting = new Setting();
            @SuppressWarnings("removal")
            ResourceLocation id = new ResourceLocation(settingTag.getString("Dim"));
            ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, id);
            setting.locked = settingTag.getBoolean("Locked");
            setting.type = Type.values()[settingTag.getByte("Type")];
            data.settings.put(key, setting);
        }
        return data;
    }

    @Override
    public @NotNull CompoundTag save(CompoundTag compoundTag) {
        compoundTag.putBoolean("AllLocked", allLocked);
        ListTag list = new ListTag();
        for (var entry: settings.entrySet()) {
            CompoundTag settingTag = new CompoundTag();
            settingTag.putString("Dim", entry.getKey().location().toString());
            settingTag.putBoolean("Locked", entry.getValue().locked);
            settingTag.putByte("Type", (byte) entry.getValue().type.ordinal());
            list.add(settingTag);
        }
        compoundTag.put("Settings", list);
        return compoundTag;
    }
}
