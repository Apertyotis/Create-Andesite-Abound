package net.apertyotis.createandesiteabound.mixin.vintageimprovements.grinder;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.content.kinetics.grinder.GrinderBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.processing.recipe.ProcessingInventory;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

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

    @WrapOperation(
        method = "addBehaviours",
        at = @At(
            value = "NEW",
            target = "(Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;)Lcom/simibubi/create/content/kinetics/belt/behaviour/DirectBeltInputBehaviour;"
        )
    )
    private DirectBeltInputBehaviour allowBeltFunnel(SmartBlockEntity be, Operation<DirectBeltInputBehaviour> original) {
        return original.call(be).allowingBeltFunnels();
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
