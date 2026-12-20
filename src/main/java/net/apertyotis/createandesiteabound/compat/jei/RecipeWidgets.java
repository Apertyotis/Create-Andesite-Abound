package net.apertyotis.createandesiteabound.compat.jei;

import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import org.jetbrains.annotations.Nullable;

public final class RecipeWidgets {
    private RecipeWidgets() {}

    public static void addWidgets(IRecipeLayoutDrawable<?> layout, IRecipeExtrasBuilder builder) {
        ProcessingWidget.addWidgets(layout, builder);
        ResearchWidget.addWidget(layout, builder);
    }

    static void add(IRecipeExtrasBuilder builder, @Nullable IRecipeWidget widget) {
        if (widget == null)
            return;
        builder.addWidget(widget);
        if (widget instanceof IJeiInputHandler handler)
            builder.addInputHandler(handler);
    }
}
