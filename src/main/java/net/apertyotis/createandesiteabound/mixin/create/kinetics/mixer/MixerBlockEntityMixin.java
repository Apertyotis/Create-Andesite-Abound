package net.apertyotis.createandesiteabound.mixin.create.kinetics.mixer;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.utility.Couple;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
import java.util.UUID;

@Mixin(value = MechanicalMixerBlockEntity.class, remap = false)
public abstract class MixerBlockEntityMixin extends BasinOperatingBlockEntity {

    @Shadow
    public int runningTicks;

    @Shadow
    public int processingTicks;

    // 创建空构造函数来通过编译器语法检查，没有实际作用
    public MixerBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    // 重写计算配方时间逻辑，一方面替代了目标原先计算方法，一方面减少了1gt机器延迟
    @Definition(id = "processingTicks", field = "Lcom/simibubi/create/content/kinetics/mixer/MechanicalMixerBlockEntity;processingTicks:I")
    @Expression("this.processingTicks < 0")
    @ModifyExpressionValue(
        method = "tick",
        at = @At("MIXINEXTRAS:EXPRESSION")
    )
    private boolean modifyProcessingTicks(boolean original) {
        if (!AllConfigs.mixer_speed_change) return original;
        // 计算配方时间
        if (processingTicks < 0) {
            float recipeSpeed = 1;
            if (currentRecipe instanceof ProcessingRecipe) {
                int t = ((ProcessingRecipe<?>) currentRecipe).getProcessingDuration();
                if (t != 0)
                    recipeSpeed = t / 100f;
            }

            // 调整了不恰当的log2函数使用，并再减少1gt时间
            processingTicks = Mth.clamp((Mth.ceillog2((int) (512 / Math.abs(getSpeed())))) * Mth.ceil(recipeSpeed * 15), 1, 512);

            // 后续为目标原先服务端播放音效逻辑
            Optional<BasinBlockEntity> basin = getBasin();
            if (level != null && basin.isPresent()) {
                Couple<SmartFluidTankBehaviour> tanks = basin.get().getTanks();
                if (!tanks.getFirst().isEmpty() || !tanks.getSecond().isEmpty())
                    level.playSound(null, worldPosition, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT,
                            SoundSource.BLOCKS, .75f, speed < 65 ? .75f : 1.5f);
            }
        }
        return false;
    }

    // 增加1tick启动延迟，来抵消抬头过快的bug
    @Inject(method = "startProcessingBasin", at = @At("TAIL"))
    private void afterStartProcessingBasin(CallbackInfo ci) {
        if (!AllConfigs.mixer_speed_change) return;
        runningTicks = -1;
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour(this));
    }

    @WrapOperation(
        method = "getMatchingRecipes",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/mixer/MechanicalMixerBlockEntity;matchBasinRecipe(Lnet/minecraft/world/item/crafting/Recipe;)Z"
        )
    )
    private boolean matchesTechnology(MechanicalMixerBlockEntity be, Recipe<?> recipe, Operation<Boolean> original) {
        OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
        UUID owner = behaviour == null ? null : behaviour.getOwner();
        return ResearchData.canExecuteRecipe(level, owner, recipe.getId()) && original.call(be, recipe);
    }
}
