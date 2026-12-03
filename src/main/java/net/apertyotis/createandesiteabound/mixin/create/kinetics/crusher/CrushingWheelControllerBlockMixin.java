package net.apertyotis.createandesiteabound.mixin.create.kinetics.crusher;

import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlock;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

@Mixin(value = CrushingWheelControllerBlock.class, remap = false)
public abstract class CrushingWheelControllerBlockMixin extends DirectionalBlock {
    protected CrushingWheelControllerBlockMixin(Properties p_52591_) {
        super(p_52591_);
    }

    @Override
    @ParametersAreNonnullByDefault
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        OwnerBehaviour.setPlacedBy(level, pos, placer);
    }
}
