package net.apertyotis.createandesiteabound;

import com.mojang.blaze3d.platform.InputConstants;
import net.apertyotis.createandesiteabound.content.research.client.ResearchScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CreateAndesiteAbound.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class AllKeys {
    public static final KeyMapping NOTE_KEY =
        new KeyMapping("caa.keybind.open_note", InputConstants.KEY_LCONTROL, "caa.keybind.category");

    public static final KeyMapping OPEN_RESEARCH =
        new KeyMapping("caa.keybind.open_research", InputConstants.KEY_K, "caa.keybind.category");

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(NOTE_KEY);
        event.register(OPEN_RESEARCH);
    }

    public static void keyHandler() {
        boolean pressed = false;
        while (AllKeys.OPEN_RESEARCH.consumeClick())
            pressed = true;

        if (pressed && Minecraft.getInstance().screen == null)
            ResearchScreen.open(null);
    }
}
