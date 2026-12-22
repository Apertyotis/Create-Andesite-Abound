package net.apertyotis.createandesiteabound.mixin.create.fluids.hosePulley;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour;
import com.simibubi.create.content.fluids.transfer.FluidManipulationBehaviour;
import it.unimi.dsi.fastutil.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(value = FluidFillingBehaviour.class, remap = false)
public abstract class FluidFillingBehaviourMixin {
    @Shadow
    PriorityQueue<FluidManipulationBehaviour.BlockPosEntry> queue;

    // 无限阈值实际为设定值 + 1，因此修改判定，使得软管滑轮可以多放置一格液体
    @Definition(id = "size", method = "Ljava/util/Set;size()I")
    @Expression("?.size() >= ?")
    @ModifyExpressionValue(method = "tryDeposit", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean preventNotFillingLastTwoFluidState(boolean original, @Local(name = "maxBlocks") int maxBlocks) {
        return ((FluidManipulationBehaviourAccessor) this).getVisited().size() > maxBlocks;
    }

    // 取消第一个 visited::add，使得软管滑轮可以放置最后一格液体
    @WrapOperation(
        method = "tryDeposit",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z", ordinal = 0)
    )
    private boolean cancelFirstAdd(Set<?> instance, Object e, Operation<Boolean> original) {
        return false;
    }

    // 由于第一个 visited::add 被取消，软管滑轮在被阻挡的位置上会重复判断
    @Definition(id = "spaceType", local = @Local(name = "spaceType"))
    @Definition(id = "BLOCKING", field = "Lcom/simibubi/create/content/fluids/transfer/FluidFillingBehaviour$SpaceType;BLOCKING:Lcom/simibubi/create/content/fluids/transfer/FluidFillingBehaviour$SpaceType;")
    @Expression("spaceType == BLOCKING")
    @ModifyExpressionValue(method = "tryDeposit", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean dequeBlocked(
        boolean original, @Cancellable CallbackInfoReturnable<Boolean> cir,
        @Local(argsOnly = true) BlockPos root, @Local(name = "currentPos") BlockPos currentPos
    ) {
        if (original) {
            if (root.equals(currentPos))
                cir.setReturnValue(false);
            else
                queue.dequeue();
        }
        return original;
    }

    @Inject(method = "canBeReplacedByFluid", at = @At("HEAD"), cancellable = true)
    private void protectBE(BlockGetter world, BlockPos pos, BlockState pState, CallbackInfoReturnable<Boolean> cir) {
        if (pState.hasBlockEntity())
            cir.setReturnValue(false);
    }
}
