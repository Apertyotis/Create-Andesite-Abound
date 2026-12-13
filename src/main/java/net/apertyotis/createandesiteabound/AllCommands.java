package net.apertyotis.createandesiteabound;

import com.mojang.brigadier.CommandDispatcher;
import net.apertyotis.createandesiteabound.content.research.command.ResearchCommand;
import net.apertyotis.createandesiteabound.content.spawnsettings.SpawnSettingsCommand;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@Mod.EventBusSubscriber(modid = MOD_ID)
public class AllCommands {
    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(ResearchCommand.construct());
        dispatcher.register(SpawnSettingsCommand.construct());
    }
}
