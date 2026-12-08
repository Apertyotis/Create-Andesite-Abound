package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vibration;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.compat.jei.category.LeavesVibratingCategory;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = LeavesVibratingCategory.class, remap = false)
public abstract class LeavesVibratingCategoryMixin {
    @WrapOperation(
        method = "getTooltipStrings(Lcom/negodya1/vintageimprovements/content/kinetics/vibration/LeavesVibratingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)Ljava/util/List;",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;add(Ljava/lang/Object;)Z"
        )
    )
    private boolean changedDuration(List<?> instance, Object e, Operation<Boolean> original) {
        return original.call(instance, Component.translatable("jei.text.processing_duration", 10));
    }
}
