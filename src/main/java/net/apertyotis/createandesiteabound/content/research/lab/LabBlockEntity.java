package net.apertyotis.createandesiteabound.content.research.lab;

import com.simibubi.create.content.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.Components;
import com.simibubi.create.foundation.utility.Lang;
import com.simibubi.create.foundation.utility.LangBuilder;
import net.apertyotis.createandesiteabound.AllPackets;
import net.apertyotis.createandesiteabound.content.research.data.PlayerResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.content.research.data.ResearchProgress;
import net.apertyotis.createandesiteabound.content.research.network.SyncResearchDataPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.UUID;

public class LabBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    private static final int SYNC_RATE = 10;
    private static final int RESEARCH_RATE = 20;

    private int syncCooldown = -1;
    private int researchCooldown = RESEARCH_RATE;
    final LabItemHandler inventory;
    final LabFluidHandler tank;
    private final LazyOptional<IItemHandler> invCap;
    private final LazyOptional<IFluidHandler> tankCap;
    private ResourceLocation recipeId;
    private UUID owner;

    private int cachedIndex = -1;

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
        CompoundTag itemTag = new CompoundTag();
        tag.put("ItemStack", inventory.itemStack.save(itemTag));
        itemTag.putByte("Count", (byte) 1);
        tag.putInt("ItemCount", inventory.itemStack.getCount());
        tag.put("FluidStack", tank.fluidStack.writeToNBT(new CompoundTag()));
        if (owner != null)
            tag.putUUID("Owner", owner);
        if (recipeId != null)
            tag.putString("Recipe", recipeId.toString());
        tag.putInt("Cooldown", researchCooldown);
    }

    @SuppressWarnings("removal")
    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        inventory.itemStack = ItemStack.of(tag.getCompound("ItemStack"));
        inventory.itemStack.setCount(tag.getInt("ItemCount"));
        tank.fluidStack = FluidStack.loadFluidStackFromNBT(tag.getCompound("FluidStack"));
        if (tag.hasUUID("Owner"))
            owner = tag.getUUID("Owner");
        if (tag.contains("Recipe", Tag.TAG_STRING))
            recipeId = new ResourceLocation(tag.getString("Recipe"));
        researchCooldown = tag.getInt("Cooldown");
    }

    public void setPlacedBy(LivingEntity placer) {
        if (placer instanceof DeployerFakePlayer deployer) {
            if (level instanceof ServerLevel serverLevel) {
                UUID id = deployer.getUUID();
                if (serverLevel.getPlayerByUUID(id) != null) {
                    owner = id;
                }
            }
        } else if ((placer instanceof ServerPlayer) && !(placer instanceof FakePlayer)) {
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
        if (level == null || level.isClientSide || isVirtual())
            return;
        if (syncCooldown > 0) {
            syncCooldown--;
            if (syncCooldown == 0) {
                syncCooldown = -1;
                notifyUpdate();
            }
        }
        if (--researchCooldown > 0)
            return;
        researchCooldown = RESEARCH_RATE;
        if (recipeId == null || !ResearchData.isResearchTarget(level, owner, recipeId))
            nextResearch();
        if (recipeId == null || (inventory.itemStack.isEmpty() && tank.fluidStack.isEmpty()))
            return;
        ResearchProgress progress = ResearchData.getProgress(level, owner, recipeId);
        if (progress == ResearchProgress.DUMMY || progress.isComplete()) {
            nextResearch();
            return;
        }
        research(progress);
    }

    private void research(ResearchProgress progress) {
        boolean forItems = true;
        int index = progress.test(inventory.itemStack, cachedIndex);
        if (index < 0) {
            index = progress.test(tank.fluidStack, cachedIndex);
            forItems = false;
        }
        cachedIndex = index;
        if (index < 0)
            return;
        int target = progress.calcTargetAmount(RESEARCH_RATE, index);
        target = Math.min(target, forItems ? inventory.itemStack.getCount() : tank.fluidStack.getAmount());
        progress.submit(level, index, target, RESEARCH_RATE);
        if (target > 0) {
            if (forItems) {
                inventory.itemStack.shrink(target);
            } else {
                tank.fluidStack.shrink(target);
            }
            queueSync();
        }
        if (progress.isComplete()) {
            onComplete();
            nextResearch();
        }
    }

    private void onComplete() {
        // noinspection DataFlowIssue
        Player player = level.getPlayerByUUID(owner);
        if (player instanceof ServerPlayer serverPlayer) {
            String key = recipeId.getNamespace() + ".research." + recipeId.getPath() + ".title";
            String name = I18n.exists(key) ? I18n.get(key) : recipeId.getPath();
            serverPlayer.displayClientMessage(Component.translatable("caa.research.complete", name), false);
            PlayerResearchData data = ResearchData.getPlayerData(level, player.getUUID());
            if (data != null)
                AllPackets.getChannel().send(
                    PacketDistributor.PLAYER.with(() -> serverPlayer), new SyncResearchDataPacket(data));
        }
    }

    private void nextResearch() {
        boolean changed = false;
        if (recipeId != null) {
            recipeId = null;
            changed = true;
        }
        if (owner != null) {
            PlayerResearchData data = ResearchData.getPlayerData(level, owner);
            if (data != null) {
                recipeId = data.getIncompleteResearchAndStart(level);
                if (recipeId != null)
                    changed = true;
            }
        }
        if (changed)
            notifyUpdate();
    }

    public boolean isValidItem(ItemStack stack) {
        if (recipeId == null)
            return false;
        ResearchProgress progress = ResearchData.getProgress(level, owner, recipeId);
        if (progress == ResearchProgress.DUMMY || progress.isComplete())
            return false;
        cachedIndex = progress.test(stack, cachedIndex);
        return cachedIndex != -1;
    }

    public boolean isValidFluid(FluidStack stack) {
        if (recipeId == null)
            return false;
        ResearchProgress progress = ResearchData.getProgress(level, owner, recipeId);
        if (progress == ResearchProgress.DUMMY || progress.isComplete())
            return false;
        cachedIndex = progress.test(stack, cachedIndex);
        return cachedIndex != -1;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (recipeId == null && inventory.itemStack.isEmpty() && tank.fluidStack.isEmpty())
            return false;
        new LangBuilder("")
            .add(Component.translatable("block.createandesiteabound.lab"))
            .forGoggles(tooltip);
        if (!inventory.itemStack.isEmpty()) {
            Lang.text("")
                .add(Components.translatable(inventory.itemStack.getDescriptionId())
                    .withStyle(ChatFormatting.GRAY))
                .add(Lang.text(" x" + inventory.itemStack.getCount())
                    .style(ChatFormatting.GREEN))
                .forGoggles(tooltip);
        }
        if (!tank.fluidStack.isEmpty()) {
            Lang.text("")
                .add(tank.fluidStack.getDisplayName().copy()
                    .withStyle(ChatFormatting.GRAY))
                .add(Component.literal("  "))
                .add(Lang.number(tank.fluidStack.getAmount())
                    .add(Lang.translate("generic.unit.millibuckets"))
                    .style(ChatFormatting.GOLD))
                .forGoggles(tooltip);
        }
        if (recipeId != null) {
            Lang.text("")
                .add(Component.translatable("caa.research.researching"))
                .forGoggles(tooltip);
            String key = recipeId.getNamespace() + ".research." + recipeId.getPath() + ".title";
            Component name = I18n.exists(key) ?
                Component.translatable(key) : Component.literal(recipeId.getPath());
            Lang.text("")
                .add(name)
                .forGoggles(tooltip, 2);
        }
        return true;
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
            if (itemStack.isEmpty()) {
                if (!LabBlockEntity.this.isValidItem(stack))
                    return stack;
            } else if (!ItemHandlerHelper.canItemStacksStack(itemStack, stack)) {
                return stack;
            }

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
            if (LabBlockEntity.this.isValidItem(itemStack))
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
            if (fluidStack.isEmpty()) {
                if (!LabBlockEntity.this.isValidFluid(resource))
                    return 0;
            } else if (!fluidStack.isFluidEqual(resource)) {
                return 0;
            }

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
            if (LabBlockEntity.this.isValidFluid(fluidStack))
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
            if (LabBlockEntity.this.isValidFluid(fluidStack))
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
