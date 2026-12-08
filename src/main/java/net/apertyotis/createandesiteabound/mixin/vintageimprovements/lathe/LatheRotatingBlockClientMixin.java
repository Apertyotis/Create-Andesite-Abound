package net.apertyotis.createandesiteabound.mixin.vintageimprovements.lathe;

import com.negodya1.vintageimprovements.VintageImprovements;
import com.negodya1.vintageimprovements.content.kinetics.lathe.LatheRotatingBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = LatheRotatingBlock.class, remap = false)
public abstract class LatheRotatingBlockClientMixin {
    @Inject(method = "appendHoverText", at = @At("HEAD"), cancellable = true)
    private void changedSpeedRequirement(ItemStack itemStack, BlockGetter getter, List<Component> list, TooltipFlag flag, CallbackInfo ci) {
        ci.cancel();
        list.add(Component.translatable(VintageImprovements.MODID + ".item_description.machine_rpm_requirements").append(" 256").withStyle(ChatFormatting.GOLD));
        list.add(Component.translatable(VintageImprovements.MODID + ".item_description.additional_machine_rpm_requirements").append(" 256").withStyle(ChatFormatting.GOLD));
    }
}
