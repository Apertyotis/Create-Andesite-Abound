package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.simibubi.create.content.fluids.OpenEndedPipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = OpenEndedPipe.class, remap = false)
public interface OpenEndedPipeAccessor {
    @Accessor("wasPulling")
    boolean caa$wasPulling();

    @Accessor("wasPulling")
    void caa$setWasPulling(boolean pulling);
}
