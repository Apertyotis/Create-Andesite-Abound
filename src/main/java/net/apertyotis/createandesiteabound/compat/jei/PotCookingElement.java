package net.apertyotis.createandesiteabound.compat.jei;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.foundation.gui.element.GuiGameElement;
import mezz.jei.api.gui.drawable.IDrawable;
import net.minecraft.client.gui.GuiGraphics;

public class PotCookingElement implements IDrawable {
    public void draw(GuiGraphics graphics, int xOffset, int yOffset) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(xOffset, yOffset, 200);
        pose.mulPose(Axis.XP.rotationDegrees(-15.5f));
        pose.mulPose(Axis.YP.rotationDegrees(22.5f));
        int scale = 23;
        GuiGameElement
            .of(net.apertyotis.createandesiteabound.AllBlocks.LID.getDefaultState())
            .atLocal(0, .65, 0)
            .scale(scale)
            .render(graphics);
        GuiGameElement
            .of(AllBlocks.BASIN.getDefaultState())
            .atLocal(0, 1.65, 0)
            .scale(scale)
            .render(graphics);
        pose.popPose();
    }

    public int getHeight() {
        return 50;
    }

    public int getWidth() {
        return 50;
    }
}