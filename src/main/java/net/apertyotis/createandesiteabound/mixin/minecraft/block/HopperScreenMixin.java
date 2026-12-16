package net.apertyotis.createandesiteabound.mixin.minecraft.block;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.HopperMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HopperScreen.class)
public abstract class HopperScreenMixin extends AbstractContainerScreen<HopperMenu> {
    @Shadow
    @Final
    private static ResourceLocation HOPPER_LOCATION;

    public HopperScreenMixin(HopperMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
        super(pMenu, pPlayerInventory, pTitle);
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void maskSlots(GuiGraphics graphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        int left = (width - imageWidth) / 2;
        int top = (height - imageHeight) / 2;
        graphics.blit(HOPPER_LOCATION, left + 43, top + 19, 36, 18,
            7, 19, 36, 18, 256, 256);
        graphics.blit(HOPPER_LOCATION, left + 97, top + 19, 36, 18,
            133, 19, 36, 18, 256, 256);
    }
}
