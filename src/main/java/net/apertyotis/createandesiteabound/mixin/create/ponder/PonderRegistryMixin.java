package net.apertyotis.createandesiteabound.mixin.create.ponder;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.foundation.ponder.PonderRegistry;
import com.simibubi.create.foundation.ponder.PonderScene;
import com.simibubi.create.foundation.ponder.PonderStoryBoardEntry;
import net.apertyotis.createandesiteabound.content.ponder.PonderVisibility;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(value = PonderRegistry.class, remap = false)
public abstract class PonderRegistryMixin {
    @WrapMethod(method = "compile(Ljava/util/List;)Ljava/util/List;")
    private static List<PonderScene> visibleScenes(List<PonderStoryBoardEntry> entries, Operation<List<PonderScene>> original) {
        return original.call(entries.stream()
            .filter(PonderVisibility.rules::visible)
            .toList());
    }
}
