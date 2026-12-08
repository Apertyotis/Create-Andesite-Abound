package net.apertyotis.createandesiteabound.mixin.vintageimprovements.centrifuge;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeStructuralBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CentrifugeStructuralBlock.class, remap = false)
public abstract class CentrifugeStructuralBlockMixin {
    @Shadow
    public abstract boolean stillValid(BlockGetter level, BlockPos pos, BlockState state, boolean directlyAdjacent);

    @WrapOperation(
        method = "updateEntityAfterFallOn",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
            ordinal = 0,
            remap = true
        )
    )
    private BlockState validate(BlockGetter instance, BlockPos blockPos, Operation<BlockState> original) {
        BlockState state = original.call(instance, blockPos);
        if (!stillValid(instance, blockPos, state, false))
            return Blocks.AIR.defaultBlockState();
        return state;
    }
}
