package net.apertyotis.createandesiteabound.compat.createoreexcavation;

import com.google.common.collect.ImmutableMap;
import com.tom.createores.block.DrillBlock;
import com.tom.createores.block.ExtractorBlock;
import com.tom.createores.jei.DrillingCategory;
import com.tom.createores.jei.ExtractingCategory;
import net.minecraft.client.gui.navigation.ScreenPosition;

import java.util.List;

public class AllCOEMachines {
    public static List<Class<?>> get() {
        return List.of(ExtractorBlock.class, DrillBlock.class);
    }

    public static void allCategories(ImmutableMap.Builder<Class<?>, ScreenPosition> builder) {
        builder.put(ExtractingCategory.class, new ScreenPosition(0, 2))
            .put(DrillingCategory.class, new ScreenPosition(0, 2));
    }
}
