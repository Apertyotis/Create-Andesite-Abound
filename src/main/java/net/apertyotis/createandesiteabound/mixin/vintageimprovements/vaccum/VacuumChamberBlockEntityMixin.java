package net.apertyotis.createandesiteabound.mixin.vintageimprovements.vaccum;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumChamberBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.utility.Couple;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Optional;


@Mixin(value = VacuumChamberBlockEntity.class, remap = false)
public abstract class VacuumChamberBlockEntityMixin extends BasinOperatingBlockEntity {

    @Shadow
    public int runningTicks;

    @Shadow
    public int processingTicks;

    public VacuumChamberBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Override
    public void writeSafe(CompoundTag tag) {
        super.writeSafe(tag);
    }

    @Definition(id = "processingTicks", field = "Lcom/negodya1/vintageimprovements/content/kinetics/vacuum_chamber/VacuumChamberBlockEntity;processingTicks:I")
    @Expression("?.processingTicks < 0")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean modifyProcessingSpeed(boolean original) {
        if (original) {
            int duration = 1;
            if (currentRecipe instanceof ProcessingRecipe<?> recipe) {
                duration = recipe.getProcessingDuration();
                duration = duration == 0 ? 100 : duration;
            }
            processingTicks = Math.max((int) (256 * duration / Math.abs(speed)), 1);

            Optional<BasinBlockEntity> basin = getBasin();
            if (basin.isPresent()) {
                Couple<SmartFluidTankBehaviour> tanks = basin.get().getTanks();
                if (!tanks.getFirst().isEmpty() || !tanks.getSecond().isEmpty()) {
                    // noinspection DataFlowIssue
                    level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT,
                        SoundSource.BLOCKS, .75f, speed < 65 ? .75f : 1.5f);
                }
            }
        }
        return false;
    }

    @Inject(method = "startProcessingBasin", at = @At("TAIL"))
    private void afterStartProcessingBasin(CallbackInfo ci) {
        runningTicks = -1;
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour(this));
    }

    @WrapMethod(method = "matchAssemblyRecipe")
    private Optional<? extends Recipe<?>> matchesTechnology(Operation<Optional<? extends Recipe<?>>> original) {
        return CallerContext.getWithContext(this, original::call);
    }
}
