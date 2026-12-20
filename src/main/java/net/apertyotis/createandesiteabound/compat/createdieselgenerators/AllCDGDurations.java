package net.apertyotis.createandesiteabound.compat.createdieselgenerators;

import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.resources.ResourceLocation;
import com.jesz.createdieselgenerators.recipes.DistillationRecipe;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.Params;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget;

public final class AllCDGDurations {

    @SuppressWarnings("removal")
    public static void register() {
        ProcessingWidget.add(new ResourceLocation("createdieselgenerators", "basin_fermenting"),
            Params.of(ProcessingRecipe.class, new ScreenRectangle(91, 42, 29, 30),
                ProcessingWidget::processingDuration));
        ProcessingWidget.add(new ResourceLocation("createdieselgenerators", "distillation"),
            Params.of(DistillationRecipe.class, AllCDGDurations::distillationArea,
                ProcessingWidget::processingDuration));
    }

    private static ScreenRectangle distillationArea(ProcessingRecipe<?> recipe) {
        int size = recipe.getFluidResults().size() + 1;
        return new ScreenRectangle(90, 117 - 22 * size, 31, 22 * size + 8);
    }
}
