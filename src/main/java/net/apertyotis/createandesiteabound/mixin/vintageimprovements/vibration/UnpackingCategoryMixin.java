package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vibration;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.compat.jei.category.UnpackingCategory;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = UnpackingCategory.class, remap = false)
public abstract class UnpackingCategoryMixin {
    @WrapOperation(
        method = "getTooltipStrings(Lnet/minecraft/world/item/crafting/CraftingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;DD)Ljava/util/List;",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;add(Ljava/lang/Object;)Z"
        )
    )
    private boolean changedDuration(List<?> instance, Object e, Operation<Boolean> original) {
        return original.call(instance, Component.translatable("jei.text.processing_duration", 10));
    }
}
