package net.apertyotis.createandesiteabound.mixin.vintageimprovements.centrifuge;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeStructuralBlock;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeStructuralBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CentrifugeStructuralBlockEntity.class, remap = false)
public abstract class CentrifugeStructuralBlockEntityMixin extends SmartBlockEntity {
    public CentrifugeStructuralBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Expression("? == null")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean validate(boolean original) {
        if (original) {
            if (getBlockState().getBlock() instanceof CentrifugeStructuralBlock block) {
                return block.stillValid(level, getBlockPos(), getBlockState(), false);
            }
        }
        return false;
    }
}
