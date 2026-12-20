package net.apertyotis.createandesiteabound.compat.createaddition;

import com.mrh0.createaddition.CreateAddition;
import com.mrh0.createaddition.config.Config;
import com.mrh0.createaddition.recipe.charging.ChargingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.Params;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget;
import net.minecraft.util.Mth;

import static net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.duration;

public final class AllCCADurations {

    public static void register() {
        ProcessingWidget.addAdjustable(CreateAddition.asResource("rolling"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(46, 22, 29, 30), AllCCADurations::rolling));

        ProcessingWidget.add(CreateAddition.asResource("charging"), Params.of(ChargingRecipe.class,
            new ScreenRectangle(85, 8, 41, 37), AllCCADurations::charging));

        ProcessingWidget.registerAssembly(CreateAddition.asResource("rolling"),
            ProcessingRecipe.class, AllCCADurations::rolling, true);
    }

    private static void rolling(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        int speed = Mth.clamp(ProcessingWidget.Adjustable.rpm / 16, 1, 512);
        int ticks = Config.ROLLING_MILL_PROCESSING_DURATION.get() * 16;
        ticks = (ticks - 1) / speed + 1;
        duration(tooltip, ticks);
    }

    private static void charging(ChargingRecipe recipe, ITooltipBuilder tooltip) {
        int rate = Math.min(recipe.getMaxChargeRate(), Config.TESLA_COIL_RECIPE_CHARGE_RATE.get());
        tooltip.add(Component.translatable("jei.text.total_energy", recipe.getEnergy()));
        tooltip.add(Component.translatable("jei.text.max_charge_rate", rate));
    }
}
