package net.apertyotis.createandesiteabound.compat.custommachinery;

import fr.frinn.custommachinery.CustomMachinery;
import fr.frinn.custommachinery.api.crafting.IMachineRecipe;
import fr.frinn.custommachinery.client.integration.jei.CMRecipeTypes;
import net.apertyotis.createandesiteabound.compat.jei.ResearchWidget;
import net.minecraft.client.gui.navigation.ScreenPosition;
import org.jetbrains.annotations.Nullable;

public final class MachineResearchPositions {
    private MachineResearchPositions() {}

    public static void register() {
        for (var id : CustomMachinery.MACHINES.keySet()) {
            var type = CMRecipeTypes.machine(id);
            if (type != null)
                ResearchWidget.register(type.getUid(), IMachineRecipe.class, MachineResearchPositions::position);
            var craft = CMRecipeTypes.craft(id);
            if (craft != null)
                ResearchWidget.register(craft.getUid(), IMachineRecipe.class, MachineResearchPositions::position);
        }
    }

    private static @Nullable ScreenPosition position(IMachineRecipe recipe) {
        var machine = CustomMachinery.MACHINES.get(recipe.getMachineId());
        if (machine == null)
            return null;
        var elements = machine.getJeiElements().isEmpty() ? machine.getGuiElements() : machine.getJeiElements();
        for (var element: elements) {
            if (element instanceof ResearchMarkPosGuiElement)
                return new ScreenPosition(element.getX(), element.getY());
        }
        return new ScreenPosition(0, 0);
    }
}
