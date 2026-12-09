package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vibration;

import com.negodya1.vintageimprovements.content.kinetics.vibration.VibratingTableBlock;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VibratingTableBlock.class, remap = false)
public abstract class VibratingTableBlockMixin {
    @Inject(method = "setPlacedBy", at = @At("TAIL"))
    private void setOwner(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack, CallbackInfo ci) {
        OwnerBehaviour.setPlacedBy(level, pos, placer);
    }
}
