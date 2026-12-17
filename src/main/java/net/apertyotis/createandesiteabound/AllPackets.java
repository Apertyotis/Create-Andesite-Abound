package net.apertyotis.createandesiteabound;

import com.simibubi.create.foundation.networking.SimplePacketBase;
import net.apertyotis.createandesiteabound.content.research.network.RequestResearchDataPacket;
import net.apertyotis.createandesiteabound.content.research.network.ResearchQueueAddPacket;
import net.apertyotis.createandesiteabound.content.research.network.ResearchQueueRemovePacket;
import net.apertyotis.createandesiteabound.content.research.network.SyncResearchDataPacket;
import net.apertyotis.createandesiteabound.content.transform.TransformingPacket;
import net.apertyotis.createandesiteabound.content.wrench.filtering.EasyFilteringPacket;
import net.apertyotis.createandesiteabound.content.hachimiGlue.HachimiGlueModificationPacket;
import net.apertyotis.createandesiteabound.foundation.GhostSupplyPacket;
import net.apertyotis.createandesiteabound.content.schematic.deploy.SimpleSchematicPlacePacket;
import net.apertyotis.createandesiteabound.content.schematic.pack.SimplePackerUsePacket;
import net.apertyotis.createandesiteabound.content.schematic.pack.SimplePackerAttackPacket;
import net.apertyotis.createandesiteabound.content.thresholdSwitch.ConfigurePreciseThresholdSwitchPacket;
import net.apertyotis.createandesiteabound.content.wrench.pickup.QuickPickupPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static net.minecraftforge.network.NetworkDirection.PLAY_TO_CLIENT;
import static net.minecraftforge.network.NetworkDirection.PLAY_TO_SERVER;

public enum AllPackets {

    PLACE_SCHEMATIC(SimpleSchematicPlacePacket.class, SimpleSchematicPlacePacket::new, PLAY_TO_SERVER),
    RECYCLE_SCHEMATIC(SimplePackerUsePacket.class, SimplePackerUsePacket::new, PLAY_TO_SERVER),
    TOGGLE_PACKER_MODE(SimplePackerAttackPacket.class, SimplePackerAttackPacket::new, PLAY_TO_SERVER),
    MODIFY_GLUE(HachimiGlueModificationPacket.class, HachimiGlueModificationPacket::new, PLAY_TO_SERVER),
    CONFIGURE_THRESHOLD_SWITCH_EX(ConfigurePreciseThresholdSwitchPacket.class, ConfigurePreciseThresholdSwitchPacket::new, PLAY_TO_SERVER),
    GET_FREE_FLUID_VESSEL(GhostSupplyPacket.class, GhostSupplyPacket::new, PLAY_TO_SERVER),
    EASY_FILTERING(EasyFilteringPacket.class, EasyFilteringPacket::new, PLAY_TO_SERVER),
    QUICK_PICKUP(QuickPickupPacket.class, QuickPickupPacket::new, PLAY_TO_SERVER),
    REQUEST_RESEARCH_DATA(RequestResearchDataPacket.class, RequestResearchDataPacket::new, PLAY_TO_SERVER),
    RESEARCH_QUEUE_ADD(ResearchQueueAddPacket.class, ResearchQueueAddPacket::new, PLAY_TO_SERVER),
    RESEARCH_QUEUE_REMOVE(ResearchQueueRemovePacket.class, ResearchQueueRemovePacket::new, PLAY_TO_SERVER),
    TRANSFORMING(TransformingPacket.class, TransformingPacket::new, PLAY_TO_SERVER),

    SYNC_RESEARCH_DATA(SyncResearchDataPacket.class, SyncResearchDataPacket::new, PLAY_TO_CLIENT);

    @SuppressWarnings("removal")
    public static final ResourceLocation CHANNEL_NAME = new ResourceLocation(CreateAndesiteAbound.MOD_ID, "main");

    public static final int NETWORK_VERSION = 3;
    public static final String NETWORK_VERSION_STR = String.valueOf(NETWORK_VERSION);
    private static SimpleChannel channel;

    private final PacketType<?> packetType;

    <T extends SimplePacketBase> AllPackets(Class<T> type, Function<FriendlyByteBuf, T> factory,
                                            NetworkDirection direction) {
        packetType = new PacketType<>(type, factory, direction);
    }

    public static void registerPackets() {
        channel = NetworkRegistry.ChannelBuilder.named(CHANNEL_NAME)
                .serverAcceptedVersions(NETWORK_VERSION_STR::equals)
                .clientAcceptedVersions(NETWORK_VERSION_STR::equals)
                .networkProtocolVersion(() -> NETWORK_VERSION_STR)
                .simpleChannel();

        for (AllPackets packet : values())
            packet.packetType.register();
    }

    public static SimpleChannel getChannel() {
        return channel;
    }

    private static class PacketType<T extends SimplePacketBase> {
        private static int index = 0;

        private final BiConsumer<T, FriendlyByteBuf> encoder;
        private final Function<FriendlyByteBuf, T> decoder;
        private final BiConsumer<T, Supplier<NetworkEvent.Context>> handler;
        private final Class<T> type;
        private final NetworkDirection direction;

        private PacketType(Class<T> type, Function<FriendlyByteBuf, T> factory, NetworkDirection direction) {
            encoder = T::write;
            decoder = factory;
            handler = (packet, contextSupplier) -> {
                NetworkEvent.Context context = contextSupplier.get();
                if (packet.handle(context)) {
                    context.setPacketHandled(true);
                }
            };
            this.type = type;
            this.direction = direction;
        }

        private void register() {
            getChannel().messageBuilder(type, index++, direction)
                    .encoder(encoder)
                    .decoder(decoder)
                    .consumerNetworkThread(handler)
                    .add();
        }
    }
}
