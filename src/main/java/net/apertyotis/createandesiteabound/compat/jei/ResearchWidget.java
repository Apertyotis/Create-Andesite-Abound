package net.apertyotis.createandesiteabound.compat.jei;

import com.google.common.collect.ImmutableMap;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.compat.jei.category.*;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.library.plugins.vanilla.crafting.CraftingRecipeCategory;
import net.apertyotis.createandesiteabound.compat.Mods;
import net.apertyotis.createandesiteabound.compat.createaddition.AllCCAMachines;
import net.apertyotis.createandesiteabound.compat.createdieselgenerators.AllCDGMachines;
import net.apertyotis.createandesiteabound.compat.createoreexcavation.AllCOEMachines;
import net.apertyotis.createandesiteabound.compat.vintageimprovements.AllVIMachines;
import net.apertyotis.createandesiteabound.content.research.client.ResearchScreen;
import net.apertyotis.createandesiteabound.content.research.client.Util;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class ResearchWidget implements IRecipeWidget, IJeiInputHandler {
    @SuppressWarnings("removal")
    public static final ResourceLocation BLUEPRINT = new ResourceLocation("createandesiteabound:textures/gui/blueprint.png");
    public static final Map<Class<?>, ScreenPosition> TARGET;
    static {
        ImmutableMap.Builder<Class<?>, ScreenPosition> builder = ImmutableMap.builder();
        builder.put(CraftingRecipeCategory.class, new ScreenPosition(62, 0));
        builder.put(BlockCuttingCategory.class, new ScreenPosition(4, 24))
            .put(CrushingCategory.class, new ScreenPosition(2, 2))
            .put(DeployingCategory.class, new ScreenPosition(4, 4))
            .put(ItemDrainCategory.class, new ScreenPosition(6, 7))
            .put(LiquidBurningCategory.class, new ScreenPosition(4, 2))
            .put(MechanicalCraftingCategory.class, new ScreenPosition(152, 80))
            .put(MillingCategory.class, new ScreenPosition(93, 7))
            .put(MixingCategory.class, new ScreenPosition(4, 4))
            .put(PackingCategory.class, new ScreenPosition(4, 4))
            .put(PolishingCategory.class, new ScreenPosition(7, 28))
            .put(PotCookingCategory.class, new ScreenPosition(4, 4))
            .put(PressingCategory.class, new ScreenPosition(4, 4))
            .put(FanBlastingCategory.class, new ScreenPosition(20, 0))
            .put(FanHauntingCategory.class, new ScreenPosition(20, 0))
            .put(FanSmokingCategory.class, new ScreenPosition(20, 0))
            .put(FanWashingCategory.class, new ScreenPosition(20, 0))
            .put(SawingCategory.class, new ScreenPosition(4, 4))
            .put(SequencedAssemblyCategory.class, new ScreenPosition(0, 90))
            .put(SpoutCategory.class, new ScreenPosition(4, 4));
        Mods.CreateAddition.executeIfInstalled(() -> () -> AllCCAMachines.allCategories(builder));
        Mods.CreateDieselGenerators.executeIfInstalled(() -> () -> AllCDGMachines.allCategories(builder));
        Mods.CreateOreExcavation.executeIfInstalled(() -> () -> AllCOEMachines.allCategories(builder));
        Mods.VintageImprovements.executeIfInstalled(() -> () -> AllVIMachines.allCategories(builder));
        TARGET = builder.build();
    }

    private final ScreenRectangle area;
    private final ResourceLocation id;

    public ResearchWidget(ScreenPosition pos, ResourceLocation id) {
        this.area = new ScreenRectangle(pos, 18, 18);
        this.id = id;
    }

    @Override
    public @NotNull ScreenPosition getPosition() {
        return area.position();
    }

    @Override
    public void drawWidget(@NotNull GuiGraphics guiGraphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SLOT.render(guiGraphics, 0, 0);
        guiGraphics.blit(BLUEPRINT, 1, 1, 0,
            0, 0, 16, 16, 16, 16);
        Player player = Minecraft.getInstance().player;
        if (player == null || !ResearchData.isResearchComplete(Minecraft.getInstance().level, player.getUUID(), id)) {
            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            pose.translate(9, 9, 0);
            pose.scale(.5f, .5f, 1);
            guiGraphics.renderItem(Items.BARRIER.getDefaultInstance(), 0, 0);
            pose.popPose();
        }
        if (mouseX >= 0 && mouseX <= 18 && mouseY >= 0 && mouseY <= 18) {
            guiGraphics.fill(0, 0, 18, 18, 200, 0x40FFFFFF);
        }
    }

    @Override
    public void getTooltip(@NotNull ITooltipBuilder tooltip, double mouseX, double mouseY) {
        if (mouseX < 0 || mouseX > 18 || mouseY < 0 || mouseY > 18)
            return;
        MutableComponent text = Component.translatable("caa.research.ui.requirement")
            .withStyle(ChatFormatting.GRAY);
        MutableComponent name = Util.getTitle(id);
        Player player = Minecraft.getInstance().player;
        if (player != null && ResearchData.isResearchComplete(Minecraft.getInstance().level, player.getUUID(), id)) {
            text.append(name.withStyle(ChatFormatting.DARK_GREEN));
        } else {
            text.append(name.withStyle(ChatFormatting.RED));
        }
        tooltip.add(text);
    }

    @Override
    public @NotNull ScreenRectangle getArea() {
        return area;
    }

    @Override
    public boolean handleInput(double mouseX, double mouseY, @NotNull IJeiUserInput input) {
        if (input.getKey().equals(InputConstants.Type.MOUSE.getOrCreate(0))) {
            if (!input.isSimulate()) {
                ResearchScreen.open(id);
            }
            return true;
        }
        return false;
    }
}
