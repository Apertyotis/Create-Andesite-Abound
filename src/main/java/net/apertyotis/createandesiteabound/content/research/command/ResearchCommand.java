package net.apertyotis.createandesiteabound.content.research.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.simibubi.create.foundation.fluid.FluidIngredient;
import com.simibubi.create.foundation.utility.Pair;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.content.research.client.Util;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchProgress;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.apertyotis.createandesiteabound.content.research.network.SyncResearchDataPacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;

public class ResearchCommand {
    public static LiteralArgumentBuilder<CommandSourceStack> construct() {
        return Commands.literal("research")
            .requires(s -> s.hasPermission(2))
            .then(Commands.literal("list")
                .then(Commands.argument("player", EntityArgument.player())
                .executes(s -> {
                    CommandSourceStack source = s.getSource();
                    Player player = EntityArgument.getPlayer(s, "player");
                    PlayerResearchData data = ResearchData.getPlayerData(player.level(), player.getUUID());
                    if (data != null && !data.getResearches().isEmpty()) {
                        MutableComponent component = Component.literal("Research record:");
                        for (var entry: data.getResearches().entrySet()) {
                            String complete = entry.getValue().isComplete() ? "√" : "×";
                            component.append("\n").append(entry.getKey().toString() + " | " + complete);
                        }
                        source.sendSuccess(() -> component, false);
                    } else {
                        source.sendSuccess(() -> Component.literal("Empty"), false);
                    }
                    return Command.SINGLE_SUCCESS;
                })))
            .then(Commands.literal("get")
                .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("researchId", ResourceLocationArgument.id())
                .executes(s -> {
                    CommandSourceStack source = s.getSource();
                    Player player = EntityArgument.getPlayer(s, "player");
                    ResourceLocation id = ResourceLocationArgument.getId(s, "researchId");
                    ResearchProgress progress = ResearchData.getProgress(player.level(), player.getUUID(), id);
                    if (progress != ResearchProgress.DUMMY) {
                        if (progress.isComplete()) {
                            source.sendSuccess(() -> Component.literal("Complete"), false);
                        } else {
                            MutableComponent component = Component.literal("Working in progress. Remaining:");
                            for (int i = 0; i < progress.getItems().length; i++) {
                                Pair<Ingredient, Integer> pair = progress.getRecipe().ingredients.get(i);
                                int remaining = pair.getSecond() - progress.getItems()[i];
                                if (remaining > 0) {
                                    String name = pair.getFirst().getItems()[0].getDisplayName().getString();
                                    String msg = "  x" + remaining + " " + name;
                                    component.append("\n").append(msg);
                                }
                            }
                            for (int i = 0; i < progress.getFluids().length; i++) {
                                FluidIngredient ingredient = progress.getRecipe().fluidIngredients.get(i);
                                int remaining = ingredient.getRequiredAmount() - progress.getFluids()[i];
                                if (remaining > 0) {
                                    String name = ingredient.getMatchingFluidStacks().get(0).getDisplayName().getString();
                                    String msg = "  " + remaining + "mB " + name;
                                    component.append("\n").append(msg);
                                }
                            }
                            source.sendSuccess(() -> component, false);
                        }
                    } else if (ResearchData.isResearchTarget(player.level(), player.getUUID(), id)) {
                        TechTreeManager.Node node = TechTreeManager.getTechNode(player.level(), id);
                        if (node != null) {
                            MutableComponent component = Component.literal("Working in progress. Remaining:");
                            for (Pair<Ingredient, Integer> pair: node.recipe.ingredients) {
                                int remaining = pair.getSecond();
                                if (remaining > 0) {
                                    String name = pair.getFirst().getItems()[0].getDisplayName().getString();
                                    String msg = "  x" + remaining + " " + name;
                                    component.append("\n").append(msg);
                                }
                            }
                            for (FluidIngredient ingredient: node.recipe.fluidIngredients) {
                                int remaining = ingredient.getRequiredAmount();
                                if (remaining > 0) {
                                    String name = ingredient.getMatchingFluidStacks().get(0).getDisplayName().getString();
                                    String msg = "  " + remaining + "mB " + name;
                                    component.append("\n").append(msg);
                                }
                            }
                            source.sendSuccess(() -> component, false);
                        } else {
                            source.sendFailure(Component.literal("Invalid researchId"));
                            return 0;
                        }
                    } else {
                        source.sendSuccess(() -> Component.literal("Not started"), false);
                    }
                    return Command.SINGLE_SUCCESS;
                }))))
            .then(Commands.literal("set")
                .then(Commands.argument("player", EntityArgument.player())
                .then(Commands.argument("researchId", ResourceLocationArgument.id())
                .then(Commands.argument("complete", BoolArgumentType.bool())
                .executes(s -> {
                    ServerPlayer player = EntityArgument.getPlayer(s, "player");
                    ResourceLocation id = ResourceLocationArgument.getId(s, "researchId");
                    boolean complete = BoolArgumentType.getBool(s, "complete");
                    boolean old = ResearchData.isResearchComplete(player.level(), player.getUUID(), id);
                    if (old == complete)
                        return Command.SINGLE_SUCCESS;
                    ResearchData.setResearchComplete(player.level(), player.getUUID(), id, complete);
                    PlayerResearchData data = ResearchData.getPlayerData(player.level(), player.getUUID());
                    if (data != null) {
                        if (complete) {
                            Component name = Util.getTitle(id);
                            player.displayClientMessage(Component.translatable("caa.research.complete", name), false);
                        }
                        AllPackets.getChannel().send(
                            PacketDistributor.PLAYER.with(() -> player), new SyncResearchDataPacket(data));
                    }
                    return Command.SINGLE_SUCCESS;
                })))))
            .then(Commands.literal("queue")
                .then(Commands.literal("list")
                    .then(Commands.argument("player", EntityArgument.player())
                    .executes(s -> {
                        CommandSourceStack source = s.getSource();
                        Player player = EntityArgument.getPlayer(s, "player");
                        PlayerResearchData data = ResearchData.getPlayerData(player.level(), player.getUUID());
                        List<ResourceLocation> list = data != null ? data.getResearchQueue() : null;
                        if (list != null && !list.isEmpty()) {
                            MutableComponent component = Component.literal("Research queue:");
                            for (ResourceLocation id: list)
                                component.append("\n").append("  " + id.toString());
                            source.sendSuccess(() -> component, false);
                        } else {
                            source.sendSuccess(() -> Component.literal("Empty"), false);
                        }
                        return Command.SINGLE_SUCCESS;
                    })))
                .then(Commands.literal("add")
                    .then(Commands.argument("player", EntityArgument.player())
                    .then(Commands.argument("researchId", ResourceLocationArgument.id())
                    .executes(s -> {
                        CommandSourceStack source = s.getSource();
                        Player player = EntityArgument.getPlayer(s, "player");
                        ResourceLocation id = ResourceLocationArgument.getId(s, "researchId");
                        if (ResearchData.canPlayerResearch(player.level(), player.getUUID(), id)) {
                            PlayerResearchData data = ResearchData.getOrCreatePlayerData(player.level(), player.getUUID());
                            if (!data.researchQueueAdd(player.level(), id)) {
                                source.sendFailure(Component.literal("Failed. Maybe already added or reached the limit (<=4)"));
                                return 0;
                            }
                        } else {
                            source.sendFailure(Component.literal("Failed. Maybe invalid researchId, completed research or incompleted dependencies."));
                            return 0;
                        }
                        return Command.SINGLE_SUCCESS;
                    }))))
                .then(Commands.literal("remove")
                    .then(Commands.argument("player", EntityArgument.player())
                    .then(Commands.argument("researchId", ResourceLocationArgument.id())
                    .executes(s -> {
                        Player player = EntityArgument.getPlayer(s, "player");
                        ResourceLocation id = ResourceLocationArgument.getId(s, "researchId");
                        PlayerResearchData data = ResearchData.getOrCreatePlayerData(player.level(), player.getUUID());
                        if (data != null && data.researchQueueContains(id)) {
                            data.researchQueueRemove(player.level(), id);
                        }
                        return Command.SINGLE_SUCCESS;
                    })))
                )
            );
    }
}
