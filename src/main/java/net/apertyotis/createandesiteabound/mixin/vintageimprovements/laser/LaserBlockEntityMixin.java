package net.apertyotis.createandesiteabound.mixin.vintageimprovements.laser;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBlockEntity;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserCuttingRecipe;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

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

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour((SmartBlockEntity)(Object) this));
    }

    @WrapMethod(method = "find")
    private Optional<LaserCuttingRecipe> matchesTechnology(
        RecipeWrapper wrapper, Level world, Operation<Optional<LaserCuttingRecipe>> original
    ) {
        return CallerContext.getWithContext(this, () -> original.call(wrapper, wrapper));
    }
}
