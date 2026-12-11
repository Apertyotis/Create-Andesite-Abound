package net.apertyotis.createandesiteabound.mixin.vintageimprovements.lathe;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.negodya1.vintageimprovements.content.kinetics.lathe.LatheRotatingBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = LatheRotatingBlockEntity.class, remap = false)
public abstract class LatheRotatingBlockEntityMixin extends KineticBlockEntity {

    @Shadow
    public float timer;

    public LatheRotatingBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @SuppressWarnings("DefaultAnnotationParam")
    @Definition(id = "isEmpty", method = "Lcom/simibubi/create/foundation/item/SmartInventory;isEmpty()Z", remap = true)
    @Expression("?.isEmpty()")
    @ModifyExpressionValue(method = "tick", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 0))
    private boolean cancelIfEmpty(boolean original, @Cancellable CallbackInfo ci) {
        if (original)
            ci.cancel();
        return original;
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/base/IRotate$SpeedLevel;getSpeedValue()F"
        )
    )
    private float modifySpeedRequirement(IRotate.SpeedLevel instance, Operation<Float> original) {
        return 256f;
    }

    @Inject(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/negodya1/vintageimprovements/content/kinetics/lathe/LatheRotatingBlockEntity;sendData()V"
        )
    )
    private void modifyProcessingSpeed(CallbackInfo ci) {
        timer--;
    }

    @Inject(method = "getProcessingSpeed", at = @At("HEAD"), cancellable = true)
    private void modifyProcessingSpeed(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(1f);
    }

    @WrapOperation(
        method = "addToTooltip",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/base/KineticBlockEntity;addToTooltip(Ljava/util/List;Z)Z"
        )
    )
    private boolean changedSpeedRequirement(LatheRotatingBlockEntity instance, List<Component> hint, boolean cutString, Operation<Boolean> original) {
        return false;
    }

    @WrapOperation(
        method = "addToTooltip",
        at = @At(
            value = "INVOKE",
            target = "Lcom/negodya1/vintageimprovements/content/kinetics/lathe/LatheRotatingBlockEntity;isSlaveSpeedRequirementFulfilled()Z"
        )
    )
    private boolean changedSpeedRequirement(LatheRotatingBlockEntity instance, Operation<Boolean> original) {
        if (level == null || Math.abs(instance.getSpeed()) < 256)
            return false;
        return Math.abs(instance.getSlaveSpeed()) >= 256;
    }

    @Expression("? != 0.0")
    @ModifyExpressionValue(method = "addToTooltip", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean changedSpeedRequirement(boolean original) {
        return original || getSpeed() != 0f;
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour(this));
    }

    @WrapMethod(method = "getRecipes")
    private List<? extends Recipe<?>> matchesTechnology(Operation<List<? extends Recipe<?>>> original) {
        return CallerContext.getWithContext(this, original::call);
    }
}
