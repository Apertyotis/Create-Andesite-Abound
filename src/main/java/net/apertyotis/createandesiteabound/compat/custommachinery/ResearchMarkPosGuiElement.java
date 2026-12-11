package net.apertyotis.createandesiteabound.compat.custommachinery;

import fr.frinn.custommachinery.api.codec.NamedCodec;
import fr.frinn.custommachinery.api.guielement.GuiElementType;
import fr.frinn.custommachinery.api.guielement.IGuiElement;
import fr.frinn.custommachinery.api.machine.MachineTile;
import fr.frinn.custommachinery.impl.guielement.AbstractGuiElement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.List;

public class ResearchMarkPosGuiElement extends AbstractGuiElement {
    public static final String ID = "caa_research_mark";
    public static final NamedCodec<ResearchMarkPosGuiElement> CODEC = NamedCodec.record(template ->
        template.group(
            NamedCodec.INT.optionalFieldOf("x", -1).forGetter(ResearchMarkPosGuiElement::getX),
            NamedCodec.INT.optionalFieldOf("y", -1).forGetter(ResearchMarkPosGuiElement::getY)
        ).apply(template, ResearchMarkPosGuiElement::new), "CAA research mark pos gui element");

    public ResearchMarkPosGuiElement(int x, int y) {
        super(new Properties(x, y, 18, 18, 0, null, null, List.of(), ID));
    }

    @Override
    public GuiElementType<? extends IGuiElement> getType() {
        return CMRegistration.RESEARCH_MARK_GUI_ELEMENT.get();
    }

    @Override
    public void handleClick(byte button, MachineTile tile, AbstractContainerMenu container, ServerPlayer player) {
        super.handleClick(button, tile, container, player);
    }
}
