package net.apertyotis.createandesiteabound.compat.createdieselgenerators;

import com.google.common.collect.ImmutableMap;
import com.jesz.createdieselgenerators.blocks.BasinLidBlock;
import com.jesz.createdieselgenerators.blocks.DistillationTankBlock;
import com.jesz.createdieselgenerators.compat.jei.BasinFermentingCategory;
import com.jesz.createdieselgenerators.compat.jei.DistillationCategory;
import net.minecraft.client.gui.navigation.ScreenPosition;

import java.util.List;

public class AllCDGMachines {
    public static List<Class<?>> get() {
        return List.of(DistillationTankBlock.class, BasinLidBlock.class);
    }

    public static void allCategories(ImmutableMap.Builder<Class<?>, ScreenPosition> builder) {
        builder.put(BasinFermentingCategory.class, new ScreenPosition(4, 4))
            .put(DistillationCategory.class, new ScreenPosition(16, 80));
    }
}
