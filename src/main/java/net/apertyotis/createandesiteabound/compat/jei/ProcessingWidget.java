package net.apertyotis.createandesiteabound.compat.jei;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.infrastructure.config.AllConfigs;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.NotNull;

import java.util.function.BiConsumer;
import java.util.function.Function;

public class ProcessingWidget <T extends Recipe<?>> implements IRecipeWidget {
    public final IRecipeLayoutDrawable<?> layout;
    public final Params<T> params;
    public final T recipe;

    private ProcessingWidget(IRecipeLayoutDrawable<?> layout, Params<T> params) {
        this.layout = layout;
        this.params = params;
        this.recipe = params.type.cast(layout.getRecipe());
    }

    public record Params<T extends Recipe<?>>(
        Class<T> type, Function<Object, ScreenRectangle> area, BiConsumer<Object, ITooltipBuilder> consumer
    ) {
        public static <R extends Recipe<?>> Params<R> of(
            Class<R> type, ScreenRectangle area, BiConsumer<R, ITooltipBuilder> consumer
        ) {
            return of(type, recipe -> area, consumer);
        }

        public static <R extends Recipe<?>> Params<R> of(
            Class<R> type, Function<R, ScreenRectangle> area, BiConsumer<R, ITooltipBuilder> consumer
        ) {
            return new Params<>(type, recipe -> area.apply(type.cast(recipe)),
                (recipe, tooltip) -> consumer.accept(type.cast(recipe), tooltip));
        }
    }

    public static <R extends Recipe<?>> void add(ResourceLocation id, Params<R> params) {
        CAAJEI.registerWidget(id, layout -> new ProcessingWidget<>(layout, params));
    }

    public static <R extends Recipe<?>> void addAdjustable(ResourceLocation id, Params<R> params) {
        CAAJEI.registerWidget(id, layout -> new Adjustable<>(layout, params));
    }

    public static void duration(ITooltipBuilder tooltip, int ticks) {
        tooltip.add(Component.translatable("jei.text.processing_duration", ticks));
    }

    public static void processingDuration(ProcessingRecipe<?> recipe, ITooltipBuilder tooltip) {
        duration(tooltip, recipe.getProcessingDuration());
    }

    @Override
    public @NotNull ScreenPosition getPosition() {
        return params.area.apply(recipe).position();
    }

    @Override
    public void getTooltip(@NotNull ITooltipBuilder tooltip, double mouseX, double mouseY) {
        ScreenRectangle area = params.area.apply(recipe);
        if (mouseX >= 0 && mouseX <= area.width() && mouseY >= 0 && mouseY <= area.height())
            params.consumer.accept(recipe, tooltip);
    }

    public static final class Adjustable<T extends Recipe<?>> extends ProcessingWidget<T> implements IJeiInputHandler {

        public static int rpm = 256;

        private Adjustable(IRecipeLayoutDrawable<?> layout, Params<T> params) {
            super(layout, new Params<>(params.type, params.area, params.consumer.andThen((recipe, tooltip) -> {
                Component speed = Component.literal(String.valueOf(rpm))
                    .withStyle(ChatFormatting.AQUA);
                tooltip.add(Component.translatable("jei.text.scroll_rpm", speed)
                    .withStyle(ChatFormatting.GRAY));
            })));
        }

        @Override
        public @NotNull ScreenRectangle getArea() {
            return params.area.apply(recipe);
        }

        @Override
        public boolean handleMouseScrolled(double mouseX, double mouseY, double delta) {
            if (delta == 0)
                return false;
            int max = AllConfigs.server().kinetics.maxRotationSpeed.get();
            int step = delta > 0 ? 1 : -1;
            if (Screen.hasShiftDown()) {
                rpm += step;
            } else {
                rpm += step * 16;
            }
            rpm = Math.max(Math.min(rpm, max), 1);
            return true;
        }
    }
}
