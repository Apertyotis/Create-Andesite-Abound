package net.apertyotis.createandesiteabound.compat.vintageimprovements;

import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeBlock;
import com.negodya1.vintageimprovements.content.kinetics.coiling.CoilingBlock;
import com.negodya1.vintageimprovements.content.kinetics.curving_press.CurvingPressBlock;
import com.negodya1.vintageimprovements.content.kinetics.grinder.GrinderBlock;
import com.negodya1.vintageimprovements.content.kinetics.helve_hammer.HelveBlock;
import com.negodya1.vintageimprovements.content.kinetics.laser.LaserBlock;
import com.negodya1.vintageimprovements.content.kinetics.lathe.LatheRotatingBlock;
import com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlock;
import com.negodya1.vintageimprovements.content.kinetics.vibration.VibratingTableBlock;

import java.util.List;

public class AllVIMachines {
    public static List<Class<?>> get() {
        return List.of(
            GrinderBlock.class, CoilingBlock.class, VacuumChamberBlock.class,
            VibratingTableBlock.class, CentrifugeBlock.class, CurvingPressBlock.class,
            HelveBlock.class, LatheRotatingBlock.class, LaserBlock.class
        );
    }
}
