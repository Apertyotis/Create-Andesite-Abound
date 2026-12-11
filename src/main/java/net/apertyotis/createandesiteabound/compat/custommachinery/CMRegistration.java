package net.apertyotis.createandesiteabound.compat.custommachinery;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import fr.frinn.custommachinery.api.ICustomMachineryAPI;
import fr.frinn.custommachinery.api.guielement.GuiElementType;

public class CMRegistration {
    public static final DeferredRegister<GuiElementType<?>> GUI_ELEMENTS =
        DeferredRegister.create(ICustomMachineryAPI.INSTANCE.modid(), GuiElementType.REGISTRY_KEY);

    public static final RegistrySupplier<GuiElementType<ResearchMarkPosGuiElement>> RESEARCH_MARK_GUI_ELEMENT =
        GUI_ELEMENTS.register("caa_research_mark_pos", () -> GuiElementType.create(ResearchMarkPosGuiElement.CODEC));

    public static void register() {
        GUI_ELEMENTS.register();
    }
}
