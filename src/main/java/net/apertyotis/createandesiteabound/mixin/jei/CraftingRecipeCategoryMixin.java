package net.apertyotis.createandesiteabound.mixin.jei;

import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.library.plugins.vanilla.crafting.CraftingRecipeCategory;
import net.apertyotis.createandesiteabound.compat.jei.ResearchWidget;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CraftingRecipeCategory.class, remap = false)
public abstract class CraftingRecipeCategoryMixin {
    @Inject(method = "createRecipeExtras(Lmezz/jei/api/gui/widgets/IRecipeExtrasBuilder;Lnet/minecraft/world/item/crafting/CraftingRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V", at = @At("TAIL"))
    private void addResearchMark(IRecipeExtrasBuilder builder, CraftingRecipe recipe, IFocusGroup focuses, CallbackInfo ci) {
        ScreenPosition pos = ResearchWidget.TARGET.get(getClass());
        if (pos == null)
            return;
        ResourceLocation id = TechTreeManager.belongsToWhichResearch(Minecraft.getInstance().level, recipe.getId());
        if (id == null)
            return;
        ResearchWidget widget = new ResearchWidget(pos, id);
        builder.addWidget(widget);
        builder.addInputHandler(widget);
    }
}
