package net.apertyotis.createandesiteabound.compat.createoreexcavation;

import com.tom.createores.block.DrillBlock;
import com.tom.createores.block.ExtractorBlock;

import java.util.List;

public class AllCOEMachines {
    public static List<Class<?>> get() {
        return List.of(ExtractorBlock.class, DrillBlock.class);
    }
}
