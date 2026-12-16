package net.apertyotis.createandesiteabound.mixin.minecraft.block;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(HopperMenu.class)
public abstract class HopperMenuMixin extends AbstractContainerMenu {
    protected HopperMenuMixin(@Nullable MenuType<?> pMenuType, int pContainerId) {
        super(pMenuType, pContainerId);
    }

    @WrapOperation(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;)V",
        at = @At(
            value = "NEW",
            target = "(I)Lnet/minecraft/world/SimpleContainer;"
        )
    )
    private static SimpleContainer oneSlotHopper(int size, Operation<SimpleContainer> original) {
        return original.call(1);
    }

    @WrapOperation(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/HopperMenu;checkContainerSize(Lnet/minecraft/world/Container;I)V"
        )
    )
    private void oneSlotHopper(Container container, int i, Operation<Void> original) {
        original.call(container, 1);
    }

    @Expression("? < 5")
    @ModifyExpressionValue(
        method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)V",
        at = @At("MIXINEXTRAS:EXPRESSION")
    )
    private boolean oneSlotHopper(boolean original, @Local(argsOnly = true) Container container) {
        addSlot(new Slot(container, 0, 80, 20));
        return false;
    }
}
