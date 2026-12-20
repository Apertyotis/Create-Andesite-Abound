package net.apertyotis.createandesiteabound.compat.createaddition;

import com.mrh0.createaddition.blocks.rolling_mill.RollingMillBlock;
import com.mrh0.createaddition.blocks.tesla_coil.TeslaCoilBlock;

import java.util.List;

public class AllCCAMachines {
    public static List<Class<?>> get() {
        return List.of(TeslaCoilBlock.class, RollingMillBlock.class);
    }
}
