package net.apertyotis.createandesiteabound.mixin.minecraft.block;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.NonNullList;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityMixin {
    @Shadow
    private int cooldownTime;

    @WrapOperation(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;withSize(ILjava/lang/Object;)Lnet/minecraft/core/NonNullList;"
        )
    )
    private NonNullList<?> oneSlotHopper(int size, Object defaultValue, Operation<NonNullList<?>> original) {
        return original.call(1, defaultValue);
    }

    @WrapOperation(
        method = "tryMoveItems",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;setCooldown(I)V"
        )
    )
    private static void modifyCooldown1(HopperBlockEntity hopper, int cooldown, Operation<Void> original) {
        original.call(hopper, 10);
    }

    @WrapOperation(
        method = "tryMoveInItem",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/HopperBlockEntity;setCooldown(I)V"
        )
    )
    private static void modifyCooldown2(HopperBlockEntity hopper, int cooldown, Operation<Void> original) {
        original.call(hopper, cooldown + 2);
    }

    @Inject(method = "isOnCustomCooldown", at = @At("HEAD"), cancellable = true)
    private void modifyCooldown3(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(cooldownTime > 10);
    }
}
