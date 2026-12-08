package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vibration;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.negodya1.vintageimprovements.content.kinetics.vibration.VibratingRecipe;
import com.negodya1.vintageimprovements.content.kinetics.vibration.VibratingTableBlockEntity;
import com.simibubi.create.foundation.item.SmartInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = VibratingTableBlockEntity.class, remap = false)
public abstract class VibratingTableBlockEntityMixin {
    @Shadow
    public SmartInventory inputInv;

    @Shadow
    public SmartInventory outputInv;

    @Shadow
    public abstract int getProcessingSpeed();

    @Unique
    private boolean caa$checkInput = true;

    @Unique
    private boolean caa$checkOutput = true;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void whenChanged(BlockEntityType<?> type, BlockPos pos, BlockState state, CallbackInfo ci) {
        inputInv.whenContentsChanged(i -> caa$checkInput = true);
        outputInv.whenContentsChanged(i -> caa$checkOutput = true);
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/item/SmartInventory;getSlots()I"
        )
    )
    private int shouldCheckOutput(SmartInventory outputInv, Operation<Integer> original, @Cancellable CallbackInfo ci) {
        if (caa$checkOutput) {
            for (int i = 0; i < outputInv.getSlots(); ++i) {
                if (outputInv.getStackInSlot(i).getCount() == outputInv.getSlotLimit(i)) {
                    caa$checkOutput = false;
                    ci.cancel();
                    break;
                }
            }
        } else {
            ci.cancel();
        }
        return 0;
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z",
            remap = true
        )
    )
    private boolean shouldFindRecipe(ItemStack instance, Operation<Boolean> original) {
        boolean empty = original.call(instance);
        if (!empty) {
            if (!caa$checkInput)
                empty = true;
            else
                caa$checkInput = false;
        }
        return empty;
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/negodya1/vintageimprovements/content/kinetics/vibration/VibratingRecipe;getProcessingDuration()I"
        )
    )
    private int modifyProcessingSpeed(VibratingRecipe instance, Operation<Integer> original) {
        int duration = original.call(instance);
        duration = (duration == 0 ? 160 : duration * 16) - getProcessingSpeed();
        return duration <= 0 ? -1 : duration;
    }
}
