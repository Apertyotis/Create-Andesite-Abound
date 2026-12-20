package net.apertyotis.createandesiteabound.compat.jei;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.foundation.utility.RegisteredObjects;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class ProcessingWidget <T extends Recipe<?>> implements IRecipeWidget {
    // 对特定 recipe category 附加控件
    private static final Map<ResourceLocation, List<Function<IRecipeLayoutDrawable<?>, IRecipeWidget>>> WIDGETS = new HashMap<>();
    private static final Map<ResourceLocation, AssemblyParams<?>> ASSEMBLY = new HashMap<>();

    public final Params<T> params;
    public final T recipe;

    private ProcessingWidget(T recipe, Params<T> params) {
        this.params = params;
        this.recipe = recipe;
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

    static void clearRegistrations() {
        WIDGETS.clear();
        ASSEMBLY.clear();
    }

    public static void registerWidget(ResourceLocation type, Function<IRecipeLayoutDrawable<?>, IRecipeWidget> factory) {
        WIDGETS.computeIfAbsent(type, k -> new ArrayList<>()).add(factory);
    }

    public static void addWidgets(IRecipeLayoutDrawable<?> layout, IRecipeExtrasBuilder extras) {
        var factories = WIDGETS.get(layout.getRecipeCategory().getRecipeType().getUid());
        if (factories == null)
            return;
        for (var factory : factories) {
            IRecipeWidget widget = factory.apply(layout);
            if (widget == null)
                continue;
            extras.addWidget(widget);
            if (widget instanceof IJeiInputHandler handler)
                extras.addInputHandler(handler);
        }
    }

    public static <R extends Recipe<?>> void add(ResourceLocation id, Params<R> params) {
        registerWidget(id, layout -> new ProcessingWidget<>(params.type.cast(layout.getRecipe()), params));
    }

    public static <R extends Recipe<?>> void addAdjustable(ResourceLocation id, Params<R> params) {
        registerWidget(id, layout -> new Adjustable<>(params.type.cast(layout.getRecipe()), params));
    }

    private record AssemblyParams<R extends Recipe<?>>(Class<R> type, BiConsumer<R, ITooltipBuilder> consumer, boolean adjustable) {
        void attach(IRecipeExtrasBuilder builder, ProcessingRecipe<?> recipe, ScreenRectangle area) {
            if (!type.isInstance(recipe))
                return;
            Params<R> params = Params.of(type, area, consumer);
            R step = type.cast(recipe);
            if (adjustable) {
                Adjustable<R> widget = new Adjustable<>(step, params);
                builder.addWidget(widget);
                builder.addInputHandler(widget);
            } else {
                builder.addWidget(new ProcessingWidget<>(step, params));
            }
        }
    }

    public static <R extends Recipe<?>> void registerAssembly(
        ResourceLocation serializer, Class<R> type, BiConsumer<R, ITooltipBuilder> consumer, boolean adjustable
    ) {
        ASSEMBLY.put(serializer, new AssemblyParams<>(type, consumer, adjustable));
    }

    public static void addAssemblyStep(IRecipeExtrasBuilder builder, ProcessingRecipe<?> recipe, int x, int width) {
        AssemblyParams<?> params = ASSEMBLY.get(RegisteredObjects.getKeyOrThrow(recipe.getSerializer()));
        if (params != null)
            params.attach(builder, recipe, new ScreenRectangle(x, 32, width, 52));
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
        if (mouseX >= 0 && mouseX < area.width() && mouseY >= 0 && mouseY < area.height())
            params.consumer.accept(recipe, tooltip);
    }

    public static final class Adjustable<T extends Recipe<?>> extends ProcessingWidget<T> implements IJeiInputHandler {

        public static int rpm = 256;

        private Adjustable(T recipe, Params<T> params) {
            super(recipe, new Params<>(params.type, params.area, params.consumer.andThen((value, tooltip) -> {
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
