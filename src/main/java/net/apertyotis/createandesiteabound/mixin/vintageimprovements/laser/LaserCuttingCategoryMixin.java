package net.apertyotis.createandesiteabound.mixin.vintageimprovements.laser;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.negodya1.vintageimprovements.compat.jei.category.LaserCuttingCategory;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserCuttingRecipe;
import com.negodya1.vintageimprovements.infrastructure.config.VintageConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LaserCuttingCategory.class, remap = false)
public abstract class LaserCuttingCategoryMixin {

    @WrapOperation(
        method = "draw(Lcom/negodya1/vintageimprovements/content/kinetics/laser/LaserCuttingRecipe;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/client/gui/GuiGraphics;DD)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V",
            remap = true
        )
    )
    private void drawDetails(
        GuiGraphics graphics, Font font, Component text, int x, int y, int color,
        Operation<Void> original, @Local(argsOnly = true) LaserCuttingRecipe recipe
    ) {
        int total = recipe.getEnergy();
        int rate = Math.min(recipe.getMaxChargeRate(), VintageConfig.server().energy.laserRecipeChargeRate.get());
        original.call(graphics, font, Component.translatable("jei.text.total_energy_and_rate", total, rate), x, y, color);
    }
}
