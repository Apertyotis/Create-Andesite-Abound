package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vibration;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.compat.jei.category.VibratingCategory;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VibratingCategory.class, remap = false)
public abstract class VibratingCategoryMixin {
    @Definition(id = "getProcessingDuration", method = "Lcom/negodya1/vintageimprovements/content/kinetics/vibration/VibratingRecipe;getProcessingDuration()I")
    @Expression("?.getProcessingDuration()")
    @ModifyExpressionValue(method = "getTooltipStrings(Lcom/negodya1/vintageimprovements/content/kinetics/vibration/VibratingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)Ljava/util/List;", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int changedDefaultDuration(int original) {
        return original == 0 ? 10 : original;
    }

    @WrapOperation(
        method = "getTooltipStrings(Lcom/negodya1/vintageimprovements/content/kinetics/vibration/VibratingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)Ljava/util/List;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;",
            remap = true
        )
    )
    private MutableComponent replaceTranslateKey(String key, Object[] args, Operation<MutableComponent> original) {
        return original.call("jei.text.processing_duration", args);
    }
}
