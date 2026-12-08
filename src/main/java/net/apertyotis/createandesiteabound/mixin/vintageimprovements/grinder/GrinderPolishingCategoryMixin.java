package net.apertyotis.createandesiteabound.mixin.vintageimprovements.grinder;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.compat.jei.category.GrinderPolishingCategory;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GrinderPolishingCategory.class, remap = false)
public abstract class GrinderPolishingCategoryMixin {
    @WrapOperation(
        method = "getTooltipStrings(Lcom/negodya1/vintageimprovements/content/kinetics/grinder/PolishingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)Ljava/util/List;",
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
