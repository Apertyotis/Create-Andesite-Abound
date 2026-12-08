package net.apertyotis.createandesiteabound.content.research.network;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

public class ResearchQueueRemovePacket extends SimplePacketBase {

    private final ResourceLocation id;

    public ResearchQueueRemovePacket(ResourceLocation id) {
        this.id = id;
    }

    public ResearchQueueRemovePacket(FriendlyByteBuf buf) {
        this.id = buf.readResourceLocation();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id);
    }

    @Override
    public boolean handle(NetworkEvent.Context context) {
        context.enqueueWork(() -> {
            Player player = context.getSender();
            if (player == null)
                return;
            PlayerResearchData data = ResearchData.getPlayerData(player.level(), player.getUUID());
            if (data == null)
                return;
            data.researchQueueRemove(player.level(), id);
        });
        return true;
    }
}