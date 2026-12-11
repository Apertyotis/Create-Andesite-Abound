package net.apertyotis.createandesiteabound.compat.createaddition;

import com.google.common.collect.ImmutableMap;
import com.mrh0.createaddition.blocks.rolling_mill.RollingMillBlock;
import com.mrh0.createaddition.blocks.tesla_coil.TeslaCoilBlock;
import com.mrh0.createaddition.compat.jei.ChargingCategory;
import com.mrh0.createaddition.compat.jei.RollingMillCategory;
import net.minecraft.client.gui.navigation.ScreenPosition;

import java.util.List;

public class AllCCAMachines {
    public static List<Class<?>> get() {
        return List.of(TeslaCoilBlock.class, RollingMillBlock.class);
    }

    public static void allCategories(ImmutableMap.Builder<Class<?>, ScreenPosition> builder) {
        builder.put(ChargingCategory.class, new ScreenPosition(14, 28))
            .put(RollingMillCategory.class, new ScreenPosition(93, 8));
    }
}
