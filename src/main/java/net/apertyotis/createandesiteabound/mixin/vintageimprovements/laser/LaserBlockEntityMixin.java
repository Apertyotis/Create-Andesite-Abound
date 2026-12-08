package net.apertyotis.createandesiteabound.mixin.vintageimprovements.laser;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LaserBlockEntity.class, remap = false)
public abstract class LaserBlockEntityMixin {
    @Shadow
    private int chargeAccumulator;

    @WrapOperation(
        method = "laserRecipe",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z",
            remap = true
        )
    )
    private boolean compareItemStack1(
        ItemStack instance, Item pItem, Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack
    ) {
        return instance.equals(stack, true);
    }

    @WrapOperation(
        method = "tryProcessInWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z",
            remap = true
        )
    )
    private boolean compareItemStack2(
        ItemStack instance, Item pItem, Operation<Boolean> original, @Local(argsOnly = true) ItemEntity entity
    ) {
        return instance.equals(entity.getItem(), true);
    }

    @SuppressWarnings("DefaultAnnotationParam")
    @Definition(id = "clamp", method = "Lnet/minecraft/util/Mth;clamp(FFF)F", remap = true)
    @Expression("? * clamp(?, ?, ?)")
    @ModifyExpressionValue(method = "laserRecipe", at = @At("MIXINEXTRAS:EXPRESSION"))
    private float modifyProcessingSpeed(float original) {
        if (chargeAccumulator == 0)
            original *= 2;
        return original;
    }
}
