package net.apertyotis.createandesiteabound.mixin.custommachinery;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.frinn.custommachinery.common.init.CustomMachineBlock;
import fr.frinn.custommachinery.common.init.CustomMachineTile;
import net.apertyotis.createandesiteabound.compat.custommachinery.SetPlacedBy;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CustomMachineBlock.class, remap = false)
public abstract class CustomMachineBlockMixin {
    @WrapOperation(
        method = "lambda$setPlacedBy$4",
        at = @At(
            value = "INVOKE",
            target = "Lfr/frinn/custommachinery/common/init/CustomMachineTile;setOwner(Lnet/minecraft/world/entity/LivingEntity;)V"
        )
    )
    private static void redirectSetOwner(CustomMachineTile instance, LivingEntity entity, Operation<Void> original) {
        SetPlacedBy.apply(instance, entity);
    }
}
