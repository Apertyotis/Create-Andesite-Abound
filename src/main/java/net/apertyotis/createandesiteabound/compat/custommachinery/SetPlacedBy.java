package net.apertyotis.createandesiteabound.compat.custommachinery;

import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import fr.frinn.custommachinery.api.machine.MachineTile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;

import java.util.UUID;

public class SetPlacedBy {
    public static void apply(BlockEntity blockEntity, LivingEntity livingEntity) {
        if (blockEntity instanceof MachineTile machine) {
            if (livingEntity instanceof DeployerFakePlayer deployer) {
                if (blockEntity.getLevel() instanceof ServerLevel serverLevel) {
                    UUID id = deployer.getUUID();
                    Player player = serverLevel.getPlayerByUUID(id);
                    machine.setOwner(player);
                }
            } else if ((livingEntity instanceof ServerPlayer) && !(livingEntity instanceof FakePlayer)) {
                machine.setOwner(livingEntity);
            }
        }
    }
}
