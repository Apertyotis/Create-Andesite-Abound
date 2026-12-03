package net.apertyotis.createandesiteabound.mixin.createdieselgenerators;

import com.jesz.createdieselgenerators.blocks.BasinLidBlock;
import com.jesz.createdieselgenerators.blocks.entity.BasinLidBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import javax.annotation.Nullable;
import javax.annotation.ParametersAreNonnullByDefault;

@Mixin(value = BasinLidBlock.class, remap = false)
public abstract class BasinLidBlockMixin extends Block {

    public BasinLidBlockMixin(Properties pProperties) {
        super(pProperties);
    }

    @ModifyExpressionValue(
        method = "use",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getValue(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;"
        ),
        remap = true
    )
    private Comparable<?> scheduleUpdate(
        Comparable<?> original, @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockPos pos
    ) {
        if ((Boolean) original && level.getBlockEntity(pos) instanceof BasinLidBlockEntity lid) {
            lid.basinChecker.scheduleUpdate();
        }
        return original;
    }

    @Override
    @ParametersAreNonnullByDefault
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        OwnerBehaviour.setPlacedBy(level, pos, placer);
    }
}
