package net.apertyotis.createandesiteabound.compat.createoreexcavation;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.utility.Lang;
import com.simibubi.create.foundation.utility.LangBuilder;
import com.tom.createores.recipe.ExcavatingRecipe;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget;
import net.apertyotis.createandesiteabound.compat.jei.ProcessingWidget.Params;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.resources.ResourceLocation;

public class AllCOEDurations {

    @SuppressWarnings("removal")
    public static void register() {
        Params<?> excavating = Params.of(ExcavatingRecipe.class,
            new ScreenRectangle(41, 26, 38, 33), AllCOEDurations::excavatingStress);
        ProcessingWidget.add(new ResourceLocation("createoreexcavation", "drilling"), excavating);
        ProcessingWidget.add(new ResourceLocation("createoreexcavation", "extractor"), excavating);
    }

    private static void excavatingStress(ExcavatingRecipe recipe, ITooltipBuilder tooltip) {
        LangBuilder rpmUnit = Lang.translate("generic.unit.rpm");
        tooltip.add(Lang.translate("tooltip.stressImpact")
            .style(ChatFormatting.GRAY)
            .component());

        int impact = recipe.getStress();
        IRotate.StressImpact impactId = IRotate.StressImpact.HIGH;
        LangBuilder builder = Lang.builder()
            .add(Lang.text(TooltipHelper.makeProgressBar(3, impactId.ordinal() + 1))
                .style(impactId.getAbsoluteColor()));
        tooltip.add(builder.add(Lang.number(impact))
            .text("x ")
            .add(rpmUnit)
            .component());
    }
}
