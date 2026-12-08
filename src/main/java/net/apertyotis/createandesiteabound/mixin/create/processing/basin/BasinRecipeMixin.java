package net.apertyotis.createandesiteabound.mixin.create.processing.basin;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.apertyotis.createandesiteabound.foundation.FilterItemHelper;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BasinRecipe.class, remap = false)
public abstract class BasinRecipeMixin {
    @Shadow
    private static boolean apply(BasinBlockEntity basin, Recipe<?> recipe, boolean test) {
        // 不会执行的方法体，仅为了通过编译器语法检查
        return false;
    }

    // 修复工作盆配方不正确匹配多产出配方过滤的问题
    @Inject(method = "match", at = @At("HEAD"), cancellable = true)
    private static void redirectFilterTest(BasinBlockEntity basin, Recipe<?> recipe, CallbackInfoReturnable<Boolean> cir) {
        if (recipe instanceof ProcessingRecipe<?> processingRecipe) {
            if (FilterItemHelper.testWithBasin(basin, processingRecipe))
                cir.setReturnValue(apply(basin, recipe, true));
            else
                cir.setReturnValue(false);
        }
    }
}
