package net.apertyotis.createandesiteabound.mixin.vintageimprovements.laser;

import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = LaserBlockEntity.class, remap = false)
interface LaserBlockEntityAccessor {
    @Invoker("onLaser")
    ProcessingResult invokeOnLaser(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler);
}
