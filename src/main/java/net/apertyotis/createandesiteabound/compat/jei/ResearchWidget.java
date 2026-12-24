package net.apertyotis.createandesiteabound.compat.jei;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.Create;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.apertyotis.createandesiteabound.content.research.client.ResearchScreen;
import net.apertyotis.createandesiteabound.content.research.client.Util;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.TechTreeManager;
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
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

public class ResearchWidget implements IRecipeWidget, IJeiInputHandler {
    @SuppressWarnings("removal")
    public static final ResourceLocation BLUEPRINT = new ResourceLocation("createandesiteabound:textures/gui/blueprint.png");
    private static final Map<ResourceLocation, Function<Object, ScreenPosition>> TARGET = new HashMap<>();
    private static final ScreenPosition ZERO = new ScreenPosition(0, 0);

    static void register() {
        TARGET.clear();
        register(MOD_ID, 4, 2, "liquid_burning");
        register(MOD_ID, 4, 4, "melting");

        register("minecraft", 62, 0, "crafting");

        register("create", 4, 24, "block_cutting", "wood_cutting");
        register("create", 2, 2, "crushing");
        register("create", 6, 7, "draining");
        register("create", 152, 80, "mechanical_crafting", "automatic_shaped");
        register("create", 93, 7, "milling");
        register("create", 7, 28, "sandpaper_polishing");
        register("create", 20, 0, "fan_blasting", "fan_haunting", "fan_smoking", "fan_washing");
        register(Create.asResource("sequenced_assembly"), SequencedAssemblyRecipe.class,
            recipe -> new ScreenPosition(recipe.resultPool.size() == 1 ? 7 : 0, 90));
        register("create", 4, 4, "deploying", "mixing", "automatic_shapeless", "automatic_brewing",
            "packing", "automatic_packing", "pressing", "sawing", "spout_filling");

        register("createaddition", 14, 28, "charging");
        register("createaddition", 93, 8, "rolling");
        register("createdieselgenerators", 4, 4, "basin_fermenting");
        register("createdieselgenerators", 16, 80, "distillation");
        register("createoreexcavation", 2, 2, "extractor", "drilling");
        register("vintageimprovements", 150, 4, "centrifugation");
        register("vintageimprovements", 4, 4, "coiling", "polishing", "grinder_sandpaper_polishing", "turning");
        register("vintageimprovements", 3, 0, "auto_curving", "curving");
        register("vintageimprovements", 3, 16, "laser_cutting");
        register("vintageimprovements", 54, 13, "pressurizing", "vacuumizing");
        register("vintageimprovements", 14, 28, "leaves_vibrating", "unpacking", "vibrating");

        MinecraftForge.EVENT_BUS.post(new GatherCategoryEvent());
    }

    @SuppressWarnings("removal")
    private static void register(String namespace, int x, int y, String... paths) {
        ScreenPosition pos = new ScreenPosition(x, y);
        for (String path : paths)
            TARGET.put(new ResourceLocation(namespace, path), recipe -> pos);
    }

    public static <R> void register(ResourceLocation type, Class<R> recipeClass, Function<R, ScreenPosition> position) {
        TARGET.put(type, recipe -> recipeClass.isInstance(recipe) ? position.apply(recipeClass.cast(recipe)) : ZERO);
    }

    public static final class GatherCategoryEvent extends Event {
        public static void clear() {
            TARGET.clear();
        }

        public static void register(ResourceLocation jeiType, int x, int y) {
            TARGET.put(jeiType, recipe -> new ScreenPosition(x, y));
        }

        public static void register(ResourceLocation jeiType, Function<Object, ScreenPosition> posGetter) {
            TARGET.put(jeiType, posGetter);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static @Nullable ResearchWidget create(IRecipeLayoutDrawable<?> layout) {
        var posGetter = TARGET.get(layout.getRecipeCategory().getRecipeType().getUid());
        if (posGetter == null)
            return null;
        ResourceLocation id;
        if (layout.getRecipe() instanceof Recipe<?> recipe) {
            id = recipe.getId();
        } else {
            IRecipeCategory category = layout.getRecipeCategory();
            id = category.getRegistryName(layout.getRecipe());
        }
        if (id == null)
            return null;
        ResourceLocation techId = TechTreeManager.belongsToWhichResearch(Minecraft.getInstance().level, id);
        if (techId == null)
            return null;
        ScreenPosition pos = posGetter.apply(layout.getRecipe());
        return pos == null ? null : new ResearchWidget(pos, techId);
    }

    public static void addWidget(IRecipeLayoutDrawable<?> layout, IRecipeExtrasBuilder extras) {
        RecipeWidgets.add(extras, create(layout));
    }

    private final ScreenRectangle area;
    private final ResourceLocation id;

    private ResearchWidget(ScreenPosition pos, ResourceLocation id) {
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
