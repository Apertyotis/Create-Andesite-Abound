package net.apertyotis.createandesiteabound.compat.createdieselgenerators;

import com.jesz.createdieselgenerators.blocks.BasinLidBlock;
import com.jesz.createdieselgenerators.blocks.DistillationTankBlock;

import java.util.List;

public class AllCDGMachines {
    public static List<Class<?>> get() {
        return List.of(DistillationTankBlock.class, BasinLidBlock.class);
    }
}
