package net.apertyotis.createandesiteabound.content.research.network;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent.Context;

public class SyncResearchDataPacket  extends SimplePacketBase {

    PlayerResearchData data;

    public SyncResearchDataPacket(PlayerResearchData data) {
        this.data = data;
    }

    public SyncResearchDataPacket(FriendlyByteBuf buf) {
        data = PlayerResearchData.deserialize(buf);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        data.serialize(buf);
    }

    @Override
    public boolean handle(Context context) {
        context.enqueueWork(() -> {
            Player player = Minecraft.getInstance().player;
            if (player != null)
                ResearchData.acceptClientReplica(player.getUUID(), data);
        });
        return true;
    }
}
