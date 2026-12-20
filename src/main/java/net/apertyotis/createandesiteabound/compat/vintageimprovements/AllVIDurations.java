package net.apertyotis.createandesiteabound.compat.vintageimprovements;

import mezz.jei.api.gui.builder.ITooltipBuilder;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserCuttingRecipe;
import com.negodya1.vintageimprovements.infrastructure.config.VintageConfig;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import com.negodya1.vintageimprovements.VintageImprovements;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.Params;
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.Recipe;

import static net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.duration;

@SuppressWarnings("removal")
public final class AllVIDurations {

    public static void register() {
        // 冲压
        Params<?> curving = Params.of(Recipe.class,
            new ScreenRectangle(71, 0, 31, 47), AllVIDurations::curving);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("curving"), curving);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("auto_curving"), curving);

        // 离心
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("centrifugation"), Params.of(
            ProcessingRecipe.class, new ScreenRectangle(24, 48, 80, 48), AllVIDurations::centrifuge));

        // 卷簧
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("coiling"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(64, 34, 32, 29), AllVIDurations::coiling));

        // 磨床
        Params<?> grinder = Params.of(ProcessingRecipe.class,
            new ScreenRectangle(64, 34, 32, 29), AllVIDurations::polishing);
        ProcessingWidget.add(VintageImprovements.asResource("polishing"), grinder);
        ProcessingWidget.add(VintageImprovements.asResource("grinder_sandpaper_polishing"), grinder);

        // 车床
        ProcessingWidget.add(VintageImprovements.asResource("turning"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(55, 25, 41, 39), AllVIDurations::turning));

        // 压缩机
        Params<?> chamber = Params.of(ProcessingRecipe.class,
            new ScreenRectangle(91, 10, 28, 65), AllVIDurations::vacuuming);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("pressurizing"), chamber);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("vacuumizing"), chamber);

        // 振动
        Params<?> vibrating = Params.of(Recipe.class,
            new ScreenRectangle(40, 20, 32, 36), AllVIDurations::vibrating);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("vibrating"), vibrating);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("unpacking"), vibrating);
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("leaves_vibrating"), vibrating);

        // 激光
        ProcessingWidget.addAdjustable(VintageImprovements.asResource("laser_cutting"), Params.of(
            LaserCuttingRecipe.class, new ScreenRectangle(79, 8, 32, 32), AllVIDurations::laser));
    }

    private static void curving(Recipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        int speed = (int) Mth.lerp(Mth.clamp(ProcessingWidget.Adjustable.rpm / 512f, 0, 1), 1, 60);
        int ticks = (119 / speed + 1) * 2 + 2;
        duration(tooltip, ticks);
    }

    private static void centrifuge(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        int speed = Mth.clamp(ProcessingWidget.Adjustable.rpm / 16, 1, 512);
        int ticks = recipe.getProcessingDuration();
        ticks = ticks == 0 ? 1600 : ticks * 16;
        ticks = Math.max((ticks - 1) / speed + 1, 2);
        duration(tooltip, ticks);
    }

    private static void coiling(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        float speed = ProcessingWidget.Adjustable.rpm / 256f;
        int ticks = (int) Math.ceil(recipe.getProcessingDuration() / speed);
        duration(tooltip, ticks);
    }

    private static void polishing(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        duration(tooltip, Math.max(recipe.getProcessingDuration(), 3));
    }

    private static void turning(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        int ticks = recipe.getProcessingDuration();
        ticks = ticks == 0 ? 200 : ticks;
        duration(tooltip, ticks);
    }

    private static void vacuuming(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        int duration = recipe.getProcessingDuration();
        duration = duration == 0 ? 100 : duration;
        int ticks = Math.max(256 * duration / ProcessingWidget.Adjustable.rpm, 1);
        duration(tooltip, ticks);
    }

    private static void vibrating(Recipe<?> recipe, ITooltipBuilder tooltip) {
        tooltip.removeAll(tooltip.toLegacyToComponents());
        int speed = Mth.clamp(ProcessingWidget.Adjustable.rpm / 16, 1, 512);
        int ticks = recipe instanceof ProcessingRecipe ? ((ProcessingRecipe<?>) recipe).getProcessingDuration() : 160;
        ticks = ticks == 0 ? 160 : ticks * 16;
        ticks = (ticks - 1) / speed + 1;
        duration(tooltip, ticks);
    }

    private static void laser(LaserCuttingRecipe recipe, ITooltipBuilder tooltip) {
        int rate = Math.min(recipe.getMaxChargeRate(), VintageConfig.server().energy.laserRecipeChargeRate.get());
        rate = (int) (rate * Mth.clamp(ProcessingWidget.Adjustable.rpm / 128.0, 0.1F, 1.0F));
        rate = Math.max(rate, 1);
        tooltip.add(Component.translatable("jei.text.total_energy", recipe.getEnergy()));
        tooltip.add(Component.translatable("jei.text.max_charge_rate", rate));
    }
}
