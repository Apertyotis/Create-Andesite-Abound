package net.apertyotis.createandesiteabound.compat.vintageimprovements;

import com.google.common.collect.ImmutableMap;
import com.negodya1.vintageimprovements.compat.jei.category.*;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeBlock;
import com.negodya1.vintageimprovements.content.kinetics.coiling.CoilingBlock;
import com.negodya1.vintageimprovements.content.kinetics.curving_press.CurvingPressBlock;
import com.negodya1.vintageimprovements.content.kinetics.grinder.GrinderBlock;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBlock;
import com.negodya1.vintageimprovements.content.kinetics.lathe.LatheRotatingBlock;
import com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlock;
import com.negodya1.vintageimprovements.content.kinetics.vibration.VibratingTableBlock;
import net.minecraft.client.gui.navigation.ScreenPosition;

import java.util.List;

public class AllVIMachines {
    public static List<Class<?>> get() {
        return List.of(
            GrinderBlock.class, CoilingBlock.class, VacuumChamberBlock.class,
            VibratingTableBlock.class, CentrifugeBlock.class, CurvingPressBlock.class,
            LatheRotatingBlock.class, LaserBlock.class
        );
    }

    public static void allCategories(ImmutableMap.Builder<Class<?>, ScreenPosition> builder) {
        builder.put(CentrifugationCategory.class, new ScreenPosition(150, 4))
            .put(CoilingCategory.class, new ScreenPosition(4, 4))
            .put(AutoCurvingCategory.class, new ScreenPosition(3, 0))
            .put(CurvingCategory.class, new ScreenPosition(3, 0))
            .put(GrinderPolishingCategory.class, new ScreenPosition(4, 4))
            .put(GrinderSandpaperPolishingCategory.class, new ScreenPosition(4, 4))
            .put(LaserCuttingCategory.class, new ScreenPosition(3, 16))
            .put(TurningCategory.class, new ScreenPosition(4, 4))
            .put(PressurizingCategory.class, new ScreenPosition(54, 13))
            .put(VacuumizingCategory.class, new ScreenPosition(54, 13))
            .put(LeavesVibratingCategory.class, new ScreenPosition(14, 28))
            .put(UnpackingCategory.class, new ScreenPosition(14, 28))
            .put(VibratingCategory.class, new ScreenPosition(14, 28));
    }
}
