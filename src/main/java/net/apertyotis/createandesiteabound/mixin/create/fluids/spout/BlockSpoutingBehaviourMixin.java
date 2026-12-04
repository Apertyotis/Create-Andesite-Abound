package net.apertyotis.createandesiteabound.mixin.create.fluids.spout;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.api.behaviour.BlockSpoutingBehaviour;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

@Mixin(value = BlockSpoutingBehaviour.class, remap = false)
public abstract class BlockSpoutingBehaviourMixin {
    @Shadow
    @Final
    private static Map<ResourceLocation, BlockSpoutingBehaviour> BLOCK_SPOUTING_BEHAVIOURS;

    @WrapMethod(method = "forEach")
    private static void matchesTechnology(Consumer<? super BlockSpoutingBehaviour> accept, Operation<Void> original) {
        if (CallerContext.CONTEXT.get() instanceof SpoutBlockEntity be && be.getLevel() != null) {
            OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
            UUID owner = behaviour == null ? null : behaviour.getOwner();
            for (var entry: BLOCK_SPOUTING_BEHAVIOURS.entrySet()) {
                if (ResearchData.canExecuteRecipe(be.getLevel(), owner, entry.getKey()))
                    accept.accept(entry.getValue());
            }
        } else {
            original.call(accept);
        }
    }
}
