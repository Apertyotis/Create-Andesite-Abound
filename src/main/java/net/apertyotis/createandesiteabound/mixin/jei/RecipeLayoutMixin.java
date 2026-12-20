package net.apertyotis.createandesiteabound.mixin.jei;

import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.library.gui.recipes.RecipeLayout;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(value = RecipeLayout.class, remap = false)
public abstract class RecipeLayoutMixin {
    @Inject(method = "create(Lmezz/jei/api/recipe/category/IRecipeCategory;Ljava/util/Collection;Ljava/lang/Object;Lmezz/jei/api/recipe/IFocusGroup;Lmezz/jei/api/runtime/IIngredientManager;Lmezz/jei/api/gui/drawable/IScalableDrawable;I)Ljava/util/Optional;", at = @At("RETURN"))
    private static void caa$addWidgets(CallbackInfoReturnable<Optional<IRecipeLayoutDrawable<?>>> cir) {
        cir.getReturnValue().ifPresent(layout -> {
            if (layout instanceof IRecipeExtrasBuilder extras)
                ProcessingWidget.addWidgets(layout, extras);
        });
    }
}
