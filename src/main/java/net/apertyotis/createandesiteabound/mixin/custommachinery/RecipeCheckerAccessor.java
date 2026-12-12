package net.apertyotis.createandesiteabound.mixin.custommachinery;

import fr.frinn.custommachinery.common.crafting.RecipeChecker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RecipeChecker.class, remap = false)
interface RecipeCheckerAccessor {
    @Accessor("inventoryChanged")
    boolean getInventoryChanged();
}
