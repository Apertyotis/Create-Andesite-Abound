package net.apertyotis.createandesiteabound.compat.create;

import com.simibubi.create.Create;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.Params;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget;
import net.minecraft.util.Mth;
import net.minecraft.world.item.crafting.Recipe;

import static net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.duration;

public final class AllCreateDurations {

    public static void register() {
        // 粉碎
        ProcessingWidget.addAdjustable(Create.asResource("milling"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(43, 19, 27, 30), AllCreateDurations::milling));
        ProcessingWidget.addAdjustable(Create.asResource("crushing"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(45, 25, 86, 45), AllCreateDurations::crushing));

        // 辊压
        ProcessingWidget.addAdjustable(Create.asResource("pressing"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(71, 0, 31, 47), AllCreateDurations::pressing));
        Params<?> packing = Params.of(ProcessingRecipe.class,
            new ScreenRectangle(91, 11, 29, 64), AllCreateDurations::pressing);
        ProcessingWidget.addAdjustable(Create.asResource("packing"), packing);
        ProcessingWidget.addAdjustable(Create.asResource("automatic_packing"), packing);

        // 装配
        ProcessingWidget.addAdjustable(Create.asResource("deploying"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(75, 2, 26, 62), AllCreateDurations::deploying));

        // 切割
        ProcessingWidget.addAdjustable(Create.asResource("sawing"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(64, 32, 32, 32), AllCreateDurations::cutting));
        Params<?> cutting = Params.of(Recipe.class,
            new ScreenRectangle(26, 27, 32, 32), AllCreateDurations::cutting);
        ProcessingWidget.addAdjustable(Create.asResource("block_cutting"), cutting);
        ProcessingWidget.addAdjustable(Create.asResource("wood_cutting"), cutting);

        // 搅拌
        Params<?> mixing = Params.of(ProcessingRecipe.class,
            new ScreenRectangle(91, 10, 28, 65), AllCreateDurations::mixing);
        ProcessingWidget.addAdjustable(Create.asResource("mixing"), mixing);
        ProcessingWidget.addAdjustable(Create.asResource("automatic_shapeless"), mixing);
        ProcessingWidget.addAdjustable(Create.asResource("automatic_brewing"), mixing);

        // 液体
        ProcessingWidget.add(Create.asResource("spout_filling"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(77, 2, 22, 61), (recipe, tooltip) -> duration(tooltip, 20)));
        ProcessingWidget.add(Create.asResource("draining"), Params.of(ProcessingRecipe.class,
            new ScreenRectangle(75, 22, 26, 22), (recipe, tooltip) -> duration(tooltip, 20)));

        // 鼓风
        Params<?> fan = Params.of(Recipe.class, new ScreenRectangle(56, 9, 49, 38),
            (recipe, tooltip) -> tooltip.add(Component.translatable("jei.text.processing_duration_with_num", 150, 16)));
        ProcessingWidget.add(Create.asResource("fan_washing"), fan);
        ProcessingWidget.add(Create.asResource("fan_smoking"), fan);
        ProcessingWidget.add(Create.asResource("fan_blasting"), fan);
        ProcessingWidget.add(Create.asResource("fan_haunting"), fan);
    }

    private static void milling(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        int speed = Mth.clamp(ProcessingWidget.Adjustable.rpm / 16, 1, 512);
        int ticks = recipe.getProcessingDuration();
        ticks = ticks == 0 ? 160 : ticks * 16;
        ticks = Math.max((ticks + speed - 1) / speed, 2);
        duration(tooltip, ticks);
    }

    private static void crushing(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        float speed = ProcessingWidget.Adjustable.rpm / 256f;
        int ticks = recipe.getProcessingDuration();
        ticks = ticks == 0 ? 30 : ticks;
        ticks = (int) Math.ceil(ticks / speed);
        duration(tooltip, ticks);
    }

    private static void pressing(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        int speed = (int) Mth.lerp(Mth.clamp(ProcessingWidget.Adjustable.rpm / 512f, 0, 1), 1, 60);
        int ticks = (119 / speed + 1) * 2 + 2;
        duration(tooltip, ticks);
    }

    private static void deploying(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        int speed = Mth.clamp(ProcessingWidget.Adjustable.rpm * 2, 8, 512);
        int ticks = (999 / speed + 1) * 2 + 499 / speed + 1;
        duration(tooltip, ticks);
    }

    private static void cutting(Recipe<?> recipe, ITooltipBuilder tooltip) {
        int speed = Mth.clamp(ProcessingWidget.Adjustable.rpm / 24, 1, 128);
        int ticks = 75 / speed + 19 / speed + 2;
        duration(tooltip, ticks);
    }

    private static void mixing(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        int duration = recipe.getProcessingDuration();
        duration = duration == 0 ? 15 : duration;
        int ticks = Math.max(256 * duration / ProcessingWidget.Adjustable.rpm, 1);
        duration(tooltip, ticks);
    }
}
