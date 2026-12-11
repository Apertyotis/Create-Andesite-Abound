package net.apertyotis.createandesiteabound.compat.custommachinery;

import fr.frinn.custommachinery.common.crafting.machine.CustomMachineRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;

public class CMJEI {
    public static ResourceLocation resolveType(Recipe<?> recipe) {
        if (recipe instanceof CustomMachineRecipe cmRecipe) {
            return cmRecipe.getMachineId();
        }
        return null;
    }
}
