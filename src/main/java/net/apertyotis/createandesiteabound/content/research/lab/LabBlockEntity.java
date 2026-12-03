package net.apertyotis.createandesiteabound.content.research.lab;

import com.simibubi.create.content.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class LabBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    private static final int SYNC_RATE = 10;
    private int syncCooldown = -1;
    final LabItemHandler inventory;
    final LabFluidHandler tank;
    private final LazyOptional<IItemHandler> invCap;
    private final LazyOptional<IFluidHandler> tankCap;
    private ResearchRecipe cachedRecipe;
    private UUID owner;

    public LabBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        inventory = new LabItemHandler();
        tank = new LabFluidHandler();
        invCap = LazyOptional.of(() -> inventory);
        tankCap = LazyOptional.of(() -> tank);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER)
            return invCap.cast();
        else if (cap == ForgeCapabilities.FLUID_HANDLER)
            return tankCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void invalidate() {
        super.invalidate();
        invCap.invalidate();
        tankCap.invalidate();
    }

    @Override
    protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        tag.put("ItemStack", inventory.itemStack.save(new CompoundTag()));
        tag.put("FluidStack", tank.fluidStack.writeToNBT(new CompoundTag()));
        tag.putUUID("Owner", owner);
        if (cachedRecipe != null)
            tag.putString("Recipe", cachedRecipe.id.toString());
    }

    @SuppressWarnings("removal")
    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        inventory.itemStack = ItemStack.of(tag.getCompound("ItemStack"));
        tank.fluidStack = FluidStack.loadFluidStackFromNBT(tag.getCompound("FluidStack"));
        if (level != null && tag.contains("Recipe", Tag.TAG_STRING)) {
            ResourceLocation id = new ResourceLocation(tag.getString("Recipe"));
            Optional<? extends Recipe<?>> recipe = level.getRecipeManager().byKey(id);
            if (recipe.isPresent() && recipe.get() instanceof ResearchRecipe researchRecipe)
                cachedRecipe = researchRecipe;
        }
        owner = tag.getUUID("Owner");
    }

    public void setPlacedBy(LivingEntity placer) {
        if (placer instanceof DeployerFakePlayer deployer) {
            if (level instanceof ServerLevel serverLevel) {
                UUID id = deployer.getUUID();
                if (serverLevel.getPlayerByUUID(id) != null) {
                    owner = id;
                }
            }
        } else if (placer instanceof ServerPlayer) {
            owner = placer.getUUID();
        }
    }

    public void queueSync() {
        if (syncCooldown == -1)
            syncCooldown = SYNC_RATE;
    }

    @Override
    public void tick() {
        super.tick();
        if (syncCooldown > 0) {
            syncCooldown--;
            if (syncCooldown == 0) {
                syncCooldown = -1;
                notifyUpdate();
            }
        }
    }

    public class LabItemHandler implements IItemHandler {

        ItemStack itemStack = ItemStack.EMPTY;

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return itemStack;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (stack.isEmpty())
                return ItemStack.EMPTY;
            if (!itemStack.isEmpty() && !ItemHandlerHelper.canItemStacksStack(itemStack, stack))
                return stack;
            int amount = Math.min(getStackLimit(stack) - itemStack.getCount(), stack.getCount());
            if (!simulate) {
                if (itemStack.isEmpty())
                    itemStack = stack.copyWithCount(amount);
                else
                    itemStack.grow(amount);
                LabBlockEntity.this.queueSync();
            }
            return stack.copyWithCount(stack.getCount() - amount);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || itemStack.isEmpty())
                return ItemStack.EMPTY;
            amount = Math.min(amount, itemStack.getCount());
            ItemStack extracted = itemStack.copyWithCount(amount);
            if (!simulate) {
                itemStack.shrink(amount);
                LabBlockEntity.this.queueSync();
            }
            return extracted;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 256;
        }

        public int getStackLimit(ItemStack stack) {
            return Math.min(stack.getMaxStackSize() * 4, 256);

        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return true;
        }
    }

    public class LabFluidHandler implements IFluidHandler {

        FluidStack fluidStack = FluidStack.EMPTY;

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            return fluidStack;
        }

        @Override
        public int getTankCapacity(int tank) {
            return 32000;
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return true;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty())
                return 0;
            if (!fluidStack.isEmpty() && !fluidStack.isFluidEqual(resource))
                return 0;
            int amount = Math.min(getTankCapacity(0) - fluidStack.getAmount(), resource.getAmount());
            if (action.execute()) {
                if (fluidStack.isEmpty()) {
                    fluidStack = resource.copy();
                    fluidStack.setAmount(amount);
                } else {
                    fluidStack.grow(amount);
                }
                LabBlockEntity.this.queueSync();
            }
            return amount;
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            if (fluidStack.isEmpty() || resource.isEmpty() || !fluidStack.isFluidEqual(resource))
                return FluidStack.EMPTY;
            int amount = Math.min(fluidStack.getAmount(), resource.getAmount());
            FluidStack extracted = fluidStack.copy();
            extracted.setAmount(amount);
            if (action.execute()) {
                fluidStack.shrink(amount);
                LabBlockEntity.this.queueSync();
            }
            return extracted;
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            if (fluidStack.isEmpty() || maxDrain <= 0)
                return FluidStack.EMPTY;
            int amount = Math.min(fluidStack.getAmount(), maxDrain);
            FluidStack extracted = fluidStack.copy();
            extracted.setAmount(amount);
            if (action.execute()) {
                fluidStack.shrink(amount);
                LabBlockEntity.this.queueSync();
            }
            return extracted;
        }
    }
}
