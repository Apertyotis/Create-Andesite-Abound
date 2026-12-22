package net.apertyotis.createandesiteabound.mixin.create.ponder;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.ponder.PonderChapter;
import com.simibubi.create.foundation.ponder.PonderRegistry;
import com.simibubi.create.foundation.ponder.ui.PonderTagScreen;
import net.apertyotis.createandesiteabound.content.ponder.PonderVisibility;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

@Mixin(PonderTagScreen.class)
public abstract class PonderTagScreenMixin {
    @ModifyExpressionValue(
        method = "init",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/ponder/PonderTagRegistry;getItems(Lcom/simibubi/create/foundation/ponder/PonderTag;)Ljava/util/Set;",
            remap = false
        )
    )
    private Set<ResourceLocation> visibleItems(Set<ResourceLocation> original) {
        // 某些标签的某些物品本就没有思索场景，不要移除
        // e.g.显示链接器的信号源
        Set<ResourceLocation> items = new LinkedHashSet<>(original);
        items.removeIf(id -> PonderRegistry.ALL.containsKey(id) && !PonderVisibility.hasScenes(id));
        return items;
    }

    @ModifyExpressionValue(method = "init",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/ponder/PonderTagRegistry;getChapters(Lcom/simibubi/create/foundation/ponder/PonderTag;)Ljava/util/Set;",
            remap = false
        )
    )
    private Set<PonderChapter> visibleChapters(Set<PonderChapter> original) {
        Set<PonderChapter> chapters = new LinkedHashSet<>(original);
        chapters.removeIf(chapter -> !PonderVisibility.hasScenes(chapter));
        return chapters;
    }

    @WrapOperation(
        method = "init",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/Map;containsKey(Ljava/lang/Object;)Z",
            ordinal = 1,
            remap = false
        )
    )
    private boolean clickableMainItem(Map<?, ?> instance, Object object, Operation<Boolean> original) {
        return original.call(instance, object) && PonderVisibility.hasScenes((ResourceLocation) object);
    }
}
