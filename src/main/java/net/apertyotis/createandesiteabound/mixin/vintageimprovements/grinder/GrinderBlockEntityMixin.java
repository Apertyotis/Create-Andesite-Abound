package net.apertyotis.createandesiteabound.mixin.vintageimprovements.grinder;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.content.kinetics.grinder.GrinderBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GrinderBlockEntity.class, remap = false)
public abstract class GrinderBlockEntityMixin extends KineticBlockEntity {
    @Shadow
    public ProcessingInventory inventory;

    public GrinderBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Inject(method = "findEntities", at = @At("HEAD"), cancellable = true)
    private void dontFindEntities(CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "spawnParticles", at = @At("HEAD"), cancellable = true)
    private void clientParticles(ItemStack stack, CallbackInfo ci) {
        if (level == null || level.isClientSide)
            ci.cancel();
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;clamp(FFF)F",
            remap = true
        )
    )
    private float modifyProcessingSpeed(float pValue, float pMin, float pMax, Operation<Float> original) {
        return inventory.appliedRecipe ? 10 : 1;
    }

    @Expression("? < 5.0")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean modifyProcessingSpeed(boolean original) {
        return inventory.remainingTime < 3;
    }
}
