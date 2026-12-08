package net.apertyotis.createandesiteabound.mixin.vintageimprovements.curving_press;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.negodya1.vintageimprovements.content.kinetics.curving_press.CurvingPressBlock;
import com.negodya1.vintageimprovements.content.kinetics.curving_press.CurvingPressBlockEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CurvingPressBlock.class, remap = false)
public abstract class CurvingPressBlockMixin {
    @WrapOperation(
        method = "onWrenched",
        at = @At(
            value = "NEW",
            target = "(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/item/ItemStack;",
            ordinal = 3
        )
    )
    private ItemStack defaultReturnPass(
        ItemLike pItem, Operation<ItemStack> original, @Local(name = "be") CurvingPressBlockEntity be,
        @Cancellable CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (be.mode != 1) {
            cir.setReturnValue(InteractionResult.PASS);
            return ItemStack.EMPTY;
        } else {
            return original.call(pItem);
        }
    }
}
