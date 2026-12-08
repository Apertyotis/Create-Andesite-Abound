package net.apertyotis.createandesiteabound.content.research.network;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent.Context;

public class ResearchQueueAddPacket extends SimplePacketBase {

    private final ResourceLocation id;

    public ResearchQueueAddPacket(ResourceLocation id) {
        this.id = id;
    }

    public ResearchQueueAddPacket(FriendlyByteBuf buf) {
        this.id = buf.readResourceLocation();
    }

    @Override
    public void write(FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(id);
    }

    @Override
    public boolean handle(Context context) {
        context.enqueueWork(() -> {
            Player player = context.getSender();
            if (player == null)
                return;
            PlayerResearchData data = ResearchData.getOrCreatePlayerData(player.level(), player.getUUID());
            if (data == null)
                return;
            if (data.canPlayerResearch(player.level(), id))
                data.researchQueueAdd(player.level(), id);
        });
        return true;
    }
}
