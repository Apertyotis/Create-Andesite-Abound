package net.apertyotis.createandesiteabound.content.fluids.vessel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.item.TooltipHelper;
import com.simibubi.create.foundation.item.render.SimpleCustomRenderer;
import net.apertyotis.createandesiteabound.AllBlocks;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.IItemDecorator;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.List;
import java.util.function.Consumer;

public class FluidVesselItem extends BlockItem {

    public FluidVesselItem(Block pBlock, Properties pProperties) {
        super(pBlock, pProperties);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return AllConfigs.SERVER.NONNULL_FLUID_VESSEL_STACKABLE.get() || getFluid(stack).isEmpty() ? 64 : 1;
    }

    public static FluidStack getFluid(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null) {
            return FluidStack.loadFluidStackFromNBT(tag.getCompound("Content"));
        }
        return FluidStack.EMPTY;
    }

    public static ItemStack of(FluidStack fluid) {
        ItemStack stack = AllBlocks.FLUID_VESSEL.asStack();
        if (!fluid.isEmpty()) {
            CompoundTag tag = stack.getOrCreateTag();
            tag.put("Content", fluid.writeToNBT(new CompoundTag()));
        }
        return stack;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(SimpleCustomRenderer.create(this, new FluidVesselItemRender()));
    }

    @Override
    @ParametersAreNonnullByDefault
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        FluidStack fluid = getFluid(stack);
        if (!fluid.isEmpty()) {
            Component component = fluid.getDisplayName().copy()
                .withStyle(ChatFormatting.GRAY)
                .append(" ")
                .append(Component.literal(String.valueOf(fluid.getAmount()))
                    .withStyle(ChatFormatting.GOLD))
                .append(Component.literal(" / %d mB".formatted(AllConfigs.SERVER.FLUID_VESSEL_CAPACITY.get() * 1000))
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(component);
        } else {
            Component hint = Component.translatable("block.createandesiteabound.fluid_vessel.tooltip.from_nothing");
            tooltip.addAll(TooltipHelper.cutTextComponent(hint, TooltipHelper.Palette.STANDARD_CREATE));
        }
    }

    @Override
    public @NotNull InteractionResult useOn(@NotNull UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown())
            return super.useOn(context);
        if (FluidVesselClickHandler.transferFluidWithBE(
            context.getLevel(), context.getClickedPos(), context.getPlayer(), context.getHand()))
            return InteractionResult.SUCCESS;
        return super.useOn(context);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, CompoundTag nbt) {
        return new VesselFluidHandlerItemStack(stack, AllConfigs.SERVER.FLUID_VESSEL_CAPACITY.get() * 1000);
    }

    public static class VesselFluidHandlerItemStack extends FluidHandlerItemStack {

        public VesselFluidHandlerItemStack(@NotNull ItemStack container, int capacity) {
            super(container, capacity);
        }

        @Override
        public @NotNull FluidStack getFluid() {
            return FluidVesselItem.getFluid(container);
        }

        @Override
        protected void setFluid(FluidStack fluid)
        {
            if (fluid.isEmpty()) {
                setContainerToEmpty();
            } else {
                CompoundTag tag = container.getOrCreateTag();
                tag.put("Content", fluid.writeToNBT(new CompoundTag()));
            }
        }

        @Override
        protected void setContainerToEmpty()
        {
            CompoundTag tag = container.getTag();
            if (tag != null) {
                tag.remove("Content");
                if (tag.getAllKeys().isEmpty()) {
                    container.setTag(null);
                }
            }
        }
    }

    public static class VesselItemDecorator implements IItemDecorator {
        @Override
        public boolean render(GuiGraphics guiGraphics, Font font, ItemStack stack, int xOffset, int yOffset) {
            FluidStack fluid = FluidVesselItem.getFluid(stack);
            if (fluid.isEmpty())
                return false;

            int x = xOffset + 1;
            int y = yOffset + 13;
            int width = Math.round(14f * fluid.getAmount() / 1000 / AllConfigs.SERVER.FLUID_VESSEL_CAPACITY.get());
            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            pose.translate(x, y, 199.9f);
            guiGraphics.fill(0, 0, 14, 2, 0xFF000000);
            guiGraphics.fill(0, 0, width, 1, 0xFF00FF00);
            pose.popPose();
            return true;
        }
    }
}
