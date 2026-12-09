package net.apertyotis.createandesiteabound.mixin.createaddition;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mrh0.createaddition.blocks.tesla_coil.TeslaCoilBlockEntity;
import com.mrh0.createaddition.energy.InternalEnergyStorage;
import com.mrh0.createaddition.recipe.charging.ChargingRecipe;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.wrapper.RecipeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

@Mixin(value = TeslaCoilBlockEntity.class, remap = false)
public abstract class TeslaCoilBlockEntityMixin {
    @Shadow
    private int chargeAccumulator;

    @WrapOperation(
        method = "chargeRecipe",
        at = @At(
            value = "INVOKE",
            target = "Lcom/mrh0/createaddition/energy/InternalEnergyStorage;internalConsumeEnergy(I)I"
        )
    )
    private int speedUpOnBelt(
        InternalEnergyStorage localEnergy, int toConsume, Operation<Integer> original,
        @Local(argsOnly = true) TransportedItemStackHandlerBehaviour handler
    ) {
        // 处理传送带上物品时，第 1tick 完成 3tick 的进度，以抵消传送带的 2gt 延迟
        if (chargeAccumulator == 0 && handler.blockEntity instanceof BeltBlockEntity) {
            toConsume *= 3;
        }
        return original.call(localEnergy, toConsume);
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour((SmartBlockEntity)(Object) this));
    }

    @WrapMethod(method = "find")
    private Optional<ChargingRecipe> matchesTechnology(RecipeWrapper wrapper, Level world, Operation<Optional<ChargingRecipe>> original) {
        return CallerContext.getWithContext(this, () -> original.call(wrapper, world));
    }
}
