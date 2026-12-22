package net.apertyotis.createandesiteabound.content.fluids;

import net.minecraft.core.BlockPos;

public interface FluidTransportBehaviourEx {
    void caa$attachFilterPos(BlockPos pos);
    BlockPos caa$getFilterPos();
    void caa$pressureChanged();
    void caa$sourceChanged();
    void caa$scheduleUpdate();
}
