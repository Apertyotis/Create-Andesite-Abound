package net.apertyotis.createandesiteabound.content.burner;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

@MethodsReturnNonnullByDefault
public class LiquidBurningRecipeWrapper implements Container {

    private final BlazeBurnerBlockEntity be;
    private FluidStack fluid;

    public LiquidBurningRecipeWrapper(BlazeBurnerBlockEntity be, FluidStack fluid) {
        this.be = be;
        this.fluid = fluid;
    }

    public @Nullable UUID getOwner() {
        OwnerBehaviour owner =  be.getBehaviour(OwnerBehaviour.TYPE);
        return owner == null ? null : owner.getOwner();
    }

    public FluidStack getFluid() {
        return fluid;
    }

    public void setFluid(FluidStack fluid) {
        this.fluid = fluid;
    }

    @Override
    public void clearContent() {
        fluid = FluidStack.EMPTY;
    }

    @Override
    public int getContainerSize() {
        return 0;
    }

    @Override
    public boolean isEmpty() {
        return fluid == null || fluid.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, @NotNull ItemStack stack) {}

    @Override
    public void setChanged() {}

    @Override
    public boolean stillValid(@NotNull Player player) {
        return false;
    }
}
