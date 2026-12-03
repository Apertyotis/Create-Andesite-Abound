package net.apertyotis.createandesiteabound.foundation;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@Mod.EventBusSubscriber(modid = MOD_ID)
public class OwnerBehaviour extends BlockEntityBehaviour {

    public static final BehaviourType<OwnerBehaviour> TYPE = new BehaviourType<>();

    private UUID owner;

    public OwnerBehaviour(SmartBlockEntity be) {
        super(be);
    }

    public UUID getOwner() {
        return owner;
    }

    public static void setPlacedBy(Level level, BlockPos pos, LivingEntity placer) {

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
