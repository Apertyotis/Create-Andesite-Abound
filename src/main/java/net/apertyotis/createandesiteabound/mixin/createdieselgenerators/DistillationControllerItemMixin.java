package net.apertyotis.createandesiteabound.mixin.createdieselgenerators;

import com.jesz.createdieselgenerators.items.DistillationControllerItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DistillationControllerItem.class, remap = false)
public abstract class DistillationControllerItemMixin {
    @WrapOperation(
        method = "useOn",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"
        ),
        remap = true
    )
    private boolean setOwner(
        Level level, BlockPos pos, BlockState state, int flags, Operation<Boolean> original,
        @Local(argsOnly = true) UseOnContext context
    ) {
        boolean result = original.call(level, pos, state, flags);
        OwnerBehaviour.setPlacedBy(level, pos, context.getPlayer());
        return result;
    }
}
