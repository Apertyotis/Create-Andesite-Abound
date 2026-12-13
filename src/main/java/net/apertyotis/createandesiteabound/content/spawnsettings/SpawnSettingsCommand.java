package net.apertyotis.createandesiteabound.content.spawnsettings;

import com.google.common.collect.ImmutableMap;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.server.command.EnumArgument;

import java.util.Locale;
import java.util.Map;

public class SpawnSettingsCommand {
    private static final Map<String, String> DimensionNameKey;

    static {
        ImmutableMap.Builder<String, String> builder = new ImmutableMap.Builder<>();
        builder.put("dut:slimeria", "planet.dut.slimeria");
        builder.put("dut:slimeria_orbit", "planet.dut.slimeria_orbit");
        builder.put("minecraft:overworld", "planet.dut.earth");
        builder.put("minecraft:the_nether", "planet.dut.earth_nether");
        builder.put("minecraft:the_end", "planet.dut.earth_end");
        builder.put("ad_astra:earth_orbit", "planet.dut.earth_orbit");
        builder.put("ad_astra:moon", "planet.dut.moon");
        builder.put("ad_astra:moon_orbit", "planet.dut.moon_orbit");
        DimensionNameKey = builder.build();
    }

    public static LiteralArgumentBuilder<CommandSourceStack> construct() {
        return Commands.literal("spawnsettings")
            .then(Commands.literal("list")
                .executes(s -> {
                    ServerLevel level = s.getSource().getLevel();
                    Map<ResourceKey<Level>, SpawnSettingsData.Setting> settings = SpawnSettingsData.getSettings(level);
                    MutableComponent msg = Component.empty();
                    if (settings.isEmpty()) {
                        msg.append(Component.translatable("caa.message.spawnlist.none"));
                    } else {
                        msg.append(Component.translatable("caa.message.spawnlist"));
                    }
                    boolean allLocked = SpawnSettingsData.isAllLocked(level);
                    for (var entry: settings.entrySet()) {
                        msg.append("\n");
                        String dimKey = DimensionNameKey.get(entry.getKey().location().toString());
                        String typeKey = "caa.message.spawntype." + entry.getValue().type.toString().toLowerCase(Locale.ROOT);
                        String lockKey = "caa.message." + ((allLocked || entry.getValue().locked) ? "locked" : "unlocked");
                        msg.append(Component.translatable("caa.message.spawnlist.text",
                            Component.translatable(dimKey), Component.translatable(typeKey), Component.translatable(lockKey)));
                    }
                    s.getSource().sendSuccess(() -> msg, false);
                    return Command.SINGLE_SUCCESS;
                }))
            .then(Commands.literal("lock")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("all")
                    .executes(s -> {
                        ServerLevel level = s.getSource().getLevel();
                        SpawnSettingsData.setAllLocked(level, true);
                        s.getSource().sendSuccess(() ->
                            Component.translatable("caa.message.spawnalllocked"), false);
                        return Command.SINGLE_SUCCESS;
                    }))
                .then(Commands.argument("dimension", DimensionArgument.dimension())
                    .executes(s -> {
                        ServerLevel level = DimensionArgument.getDimension(s, "dimension");
                        SpawnSettingsData data = SpawnSettingsData.get(level);
                        SpawnSettingsData.Setting setting = data.settings.computeIfAbsent(
                            level.dimension(), k -> new SpawnSettingsData.Setting());
                        setting.locked = true;
                        data.setDirty();
                        String dimKey = DimensionNameKey.get(level.dimension().location().toString());
                        s.getSource().sendSuccess(() -> Component.translatable("caa.message.lockspawn.locked",
                            Component.translatable(dimKey)), false);
                        return Command.SINGLE_SUCCESS;
                    })))
            .then(Commands.literal("unlock")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("all")
                    .executes(s -> {
                        ServerLevel level = s.getSource().getLevel();
                        SpawnSettingsData data = SpawnSettingsData.get(level);
                        data.allLocked = false;
                        for (SpawnSettingsData.Setting setting: data.settings.values()) {
                            setting.locked = false;
                        }
                        data.setDirty();
                        s.getSource().sendSuccess(() ->
                            Component.translatable("caa.message.spawnallunlocked"), false);
                        return Command.SINGLE_SUCCESS;
                    }))
                .then(Commands.argument("dimension", DimensionArgument.dimension())
                    .executes(s -> {
                        ServerLevel level = DimensionArgument.getDimension(s, "dimension");
                        SpawnSettingsData data = SpawnSettingsData.get(level);
                        SpawnSettingsData.Setting setting = data.settings.get(level.dimension());
                        if (setting != null && setting.locked) {
                            setting.locked = false;
                            data.setDirty();
                        }
                        String dimKey = DimensionNameKey.get(level.dimension().location().toString());
                        s.getSource().sendSuccess(() -> Component.translatable("caa.message.lockspawn.unlocked",
                            Component.translatable(dimKey)), false);
                        return Command.SINGLE_SUCCESS;
                    })))
            .then(Commands.literal("set")
                .then(Commands.argument("dimension", DimensionArgument.dimension())
                    .then(Commands.argument("type", EnumArgument.enumArgument(SpawnSettingsData.Type.class))
                        .executes(s -> {
                            ServerLevel level = DimensionArgument.getDimension(s, "dimension");
                            SpawnSettingsData.Type type = s.getArgument("type", SpawnSettingsData.Type.class);
                            if (SpawnSettingsData.isAllLocked(level)) {
                                if (!s.getSource().hasPermission(2)) {
                                    s.getSource().sendFailure(Component.translatable("caa.message.spawnalllocked"));
                                    return 1;
                                }
                            } else if (SpawnSettingsData.isLocked(level)) {
                                if (!s.getSource().hasPermission(2)) {
                                    String dimKey = DimensionNameKey.get(level.dimension().location().toString());
                                    s.getSource().sendFailure(Component.translatable("caa.message.spawnlocked",
                                        Component.translatable(dimKey)));
                                    return 1;
                                }
                            }

                            SpawnSettingsData.set(level, type);
                            MutableComponent msg = Component.empty();
                            String dimKey = DimensionNameKey.get(level.dimension().location().toString());
                            String typeKey = "caa.message.spawntype." + type.toString().toLowerCase(Locale.ROOT);
                            msg.append(Component.translatable("caa.message.setspawn",
                                Component.translatable(dimKey), Component.translatable(typeKey)));
                            s.getSource().sendSuccess(() -> msg, false);
                            return Command.SINGLE_SUCCESS;
                        }))));
    }
}
