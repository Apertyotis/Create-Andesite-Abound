package net.apertyotis.createandesiteabound.mixin.vintageimprovements.centrifuge;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugationRecipe;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeBlockEntity;
import com.negodya1.vintageimprovements.content.kinetics.centrifuge.CentrifugeStructuralBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.item.SmartInventory;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;

@Mixin(value = CentrifugeBlockEntity.class, remap = false)
public abstract class CentrifugeBlockEntityMixin extends KineticBlockEntity {

    @Unique
    private boolean caa$updateComparator = false;

    @Unique
    private boolean caa$searchRecipe = true;

    @Shadow
    public SmartInventory inputInv;

    @Shadow
    public SmartInventory outputInv;

    @Shadow
    public SmartFluidTankBehaviour inputTank;

    @Shadow
    public SmartFluidTankBehaviour outputTank;

    @Shadow
    private boolean redstoneApp;

    @Shadow
    public abstract int getProcessingSpeed();

    public CentrifugeBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void whenInvChanged(BlockEntityType<?> type, BlockPos pos, BlockState state, CallbackInfo ci) {
        inputInv.whenContentsChanged(i -> caa$updateComparator = caa$searchRecipe = true);
        outputInv.whenContentsChanged(i -> caa$updateComparator = caa$searchRecipe = true);
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void whenTankChanged(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        inputTank.whenFluidUpdates(() -> caa$updateComparator = caa$searchRecipe = true);
        outputTank.whenFluidUpdates(() -> caa$updateComparator = caa$searchRecipe = true);
    }

    @Expression("? > 0")
    @Inject(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private void updateWhenChanged(CallbackInfo ci) {
        if (redstoneApp && caa$updateComparator) {
            BlockPos center = getBlockPos();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0)
                        continue;
                    // noinspection DataFlowIssue
                    BlockEntity be = level.getBlockEntity(center.offset(dx, 0, dz));
                    if (be instanceof CentrifugeStructuralBlockEntity cbe) {
                        cbe.notifyUpdate();
                    }
                }
            }
            caa$updateComparator = false;
        }
    }

    @Inject(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/item/SmartInventory;getSlots()I"
        ),
        cancellable = true
    )
    private void searchWhenChanged(CallbackInfo ci) {
        if (caa$searchRecipe)
            caa$searchRecipe = false;
        else
            ci.cancel();
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/negodya1/vintageimprovements/content/kinetics/centrifuge/CentrifugationRecipe;getProcessingDuration()I"
        )
    )
    private int modifyProcessingTime(CentrifugationRecipe instance, Operation<Integer> original) {
        int duration = original.call(instance) * 16;
        duration = (duration == 0 ? 1600 : duration) - getProcessingSpeed();
        return duration <= 0 ? -1 : duration;
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour(this));
    }

    @WrapMethod(method = "getRecipes")
    private List<Recipe<?>> matchesTechnology1(Operation<List<Recipe<?>>> original) {
        return CallerContext.getWithContext(this, original::call);
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/processing/sequenced/SequencedAssemblyRecipe;getRecipe(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/RecipeType;Ljava/lang/Class;)Ljava/util/Optional;"
        )
    )
    private Optional<?> matchesTechnology2(
        Level level, ItemStack stack, RecipeType<?> type, Class<?> clazz, Operation<Optional<?>> original
    ) {
        return CallerContext.getWithContext(this, () -> original.call(level, stack, type, clazz));
    }

    @WrapOperation(
        method = "process",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/processing/sequenced/SequencedAssemblyRecipe;getRecipe(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/RecipeType;Ljava/lang/Class;)Ljava/util/Optional;"
        )
    )
    private Optional<?> matchesTechnology3(
        Level level, ItemStack stack, RecipeType<?> type, Class<?> clazz, Operation<Optional<?>> original
    ) {
        return CallerContext.getWithContext(this, () -> original.call(level, stack, type, clazz));
    }
}
