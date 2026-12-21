package net.apertyotis.createandesiteabound.content.research.network;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.PacketDistributor;

public class RequestResearchDataPacket extends SimplePacketBase {

    public RequestResearchDataPacket() {}

    public RequestResearchDataPacket(FriendlyByteBuf ignored) {}

    @Override
    public void write(FriendlyByteBuf buf) {}

    @Override
    public boolean handle(Context context) {
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null)
                return;
            PlayerResearchData data = ResearchData.getOrCreatePlayerData(player.level(), player.getUUID());
            if (data == null)
                return;
            AllPackets.getChannel().send(
                PacketDistributor.PLAYER.with(() -> player), new SyncResearchDataPacket(data));
        });
        return true;
    }
}
