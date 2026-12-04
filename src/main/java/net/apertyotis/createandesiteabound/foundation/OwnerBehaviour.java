package net.apertyotis.createandesiteabound.foundation;

import com.google.common.collect.ImmutableSet;
import com.simibubi.create.content.fluids.drain.ItemDrainBlock;
import com.simibubi.create.content.fluids.spout.SpoutBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlock;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import com.simibubi.create.content.kinetics.deployer.DeployerBlock;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlock;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlock;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlock;
import com.simibubi.create.content.kinetics.saw.SawBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.compat.Mods;
import net.apertyotis.createandesiteabound.compat.createaddition.AllCCAMachines;
import net.apertyotis.createandesiteabound.compat.createdieselgenerators.AllCDGMachines;
import net.apertyotis.createandesiteabound.compat.createoreexcavation.AllCOEMachines;
import net.apertyotis.createandesiteabound.compat.vintageimprovements.AllVIMachines;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;

import java.util.Set;
import java.util.UUID;

public class OwnerBehaviour extends BlockEntityBehaviour {

    public static final BehaviourType<OwnerBehaviour> TYPE = new BehaviourType<>();
    public static final Set<Class<?>> TARGET_BLOCKS;

    static {
        ImmutableSet.Builder<Class<?>> builder = ImmutableSet.builder();
        builder.add(
            EncasedFanBlock.class, ItemDrainBlock.class, MillstoneBlock.class, CrushingWheelBlock.class,
            CrushingWheelControllerBlock.class, MechanicalPressBlock.class, MechanicalMixerBlock.class,
            SpoutBlock.class, DeployerBlock.class, SawBlock.class, MechanicalCrafterBlock.class
        );
        Mods.CreateDieselGenerators.runIfInstalled(() -> AllCDGMachines::get).ifPresent(builder::addAll);
        Mods.CreateOreExcavation.runIfInstalled(() -> AllCOEMachines::get).ifPresent(builder::addAll);
        Mods.CreateAddition.runIfInstalled(() -> AllCCAMachines::get).ifPresent(builder::addAll);
        Mods.VintageImprovements.runIfInstalled(() -> AllVIMachines::get).ifPresent(builder::addAll);
        TARGET_BLOCKS = builder.build();
    }

    private UUID owner;

    public OwnerBehaviour(SmartBlockEntity be) {
        super(be);
    }

    public void setOwner(UUID id) {
        owner = id;
    }

    public UUID getOwner() {
        return owner;
    }

    public static void setPlacedBy(Level level, BlockPos pos, LivingEntity placer) {
        OwnerBehaviour behaviour = BlockEntityBehaviour.get(level, pos, TYPE);
        if (behaviour == null)
            return;
        if (placer instanceof DeployerFakePlayer deployer) {
            if (level instanceof ServerLevel serverLevel) {
                UUID id = deployer.getUUID();
                if (serverLevel.getPlayerByUUID(id) != null) {
                    behaviour.owner = id;
                }
            }
        } else if ((placer instanceof ServerPlayer) && !(placer instanceof FakePlayer)) {
            behaviour.owner = placer.getUUID();
        }
    }

    @Override
    public void write(CompoundTag nbt, boolean clientPacket) {
        super.write(nbt, clientPacket);
        if (owner != null)
            nbt.putUUID("CAAOwner", owner);
    }

    @Override
    public void read(CompoundTag nbt, boolean clientPacket) {
        super.read(nbt, clientPacket);
        if (nbt.hasUUID("CAAOwner"))
            owner = nbt.getUUID("CAAOwner");
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }
}
