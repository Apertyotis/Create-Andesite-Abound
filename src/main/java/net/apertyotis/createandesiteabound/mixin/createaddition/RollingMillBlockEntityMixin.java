package net.apertyotis.createandesiteabound.mixin.createaddition;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.mrh0.createaddition.blocks.rolling_mill.RollingMillBlockEntity;
import com.mrh0.createaddition.recipe.rolling.RollingRecipe;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Optional;

@Mixin(value = RollingMillBlockEntity.class, remap = false)
public abstract class RollingMillBlockEntityMixin {

    @Shadow
    protected abstract void process();

    @Definition(id = "timer", field = "Lcom/mrh0/createaddition/blocks/rolling_mill/RollingMillBlockEntity;timer:I")
    @Expression("?.timer > 0")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean immediatelyProcessing(boolean original, @Cancellable CallbackInfo ci) {
        RollingMillBlockEntity self = (RollingMillBlockEntity)(Object) this;
        // noinspection DataFlowIssue
        if (self.getLevel().isClientSide)
            return original;

        self.timer -= self.getProcessingSpeed();
        if (self.timer <= 0)
            process();
        else
            ci.cancel();
        return false;
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "FIELD",
            target = "Lcom/mrh0/createaddition/blocks/rolling_mill/RollingMillBlockEntity;timer:I",
            opcode = Opcodes.PUTFIELD
        )
    )
    private void defaultDuration(RollingMillBlockEntity instance, int value, Operation<Void> original) {
        original.call(instance, 100);
    }

    @Inject(method = "getProcessingDuration", at = @At("RETURN"), cancellable = true)
    private static void scaledDuration(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValue() * 16);
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour((SmartBlockEntity)(Object) this));
    }

    @WrapMethod(method = "find")
    private Optional<RollingRecipe> matchesTechnology(RecipeWrapper inv, Level world, Operation<Optional<RollingRecipe>> original) {
        return CallerContext.getWithContext(this, () -> original.call(inv, world));
    }
}
