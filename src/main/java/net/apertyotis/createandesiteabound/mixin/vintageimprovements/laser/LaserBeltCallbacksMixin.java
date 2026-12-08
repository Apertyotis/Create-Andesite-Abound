package net.apertyotis.createandesiteabound.mixin.vintageimprovements.laser;

import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBeltCallbacks;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LaserBeltCallbacks.class, remap = false)
public abstract class LaserBeltCallbacksMixin {
    @Inject(method = "onItemReceived", at = @At("HEAD"), cancellable = true)
    private static void redirectOnItemReceived(
        TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler, LaserBlockEntity be,
        CallbackInfoReturnable<ProcessingResult> cir
    ) {
        cir.setReturnValue(((LaserBlockEntityAccessor) be).invokeOnLaser(transported, handler));
    }
}
