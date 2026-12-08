package net.apertyotis.createandesiteabound.mixin.create.fluids.spout;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.api.behaviour.BlockSpoutingBehaviour;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.apertyotis.createandesiteabound.mixin.create.kinetics.belt.BeltInventoryAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.function.Consumer;

@Mixin(value = SpoutBlockEntity.class, remap = false)
public abstract class SpoutBlockEntityMixin extends SmartBlockEntity {

    @Shadow
    public int processingTicks;

    // 创建空构造函数来通过编译器语法检查，没有实际作用
    public SpoutBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // 减少注液器1tick工作时间
    @Inject(method = "tick",
        at = @At(
            value = "FIELD",
            target = "Lcom/simibubi/create/content/fluids/spout/SpoutBlockEntity;processingTicks:I",
            opcode = Opcodes.PUTFIELD,
            ordinal = 0,
            shift = At.Shift.AFTER
        )
    )
    private void afterTick(CallbackInfo ci) {
        if (processingTicks == 19)
            processingTicks--;
    }

    @Definition(id = "processingTicks", field = "Lcom/simibubi/create/content/fluids/spout/SpoutBlockEntity;processingTicks:I")
    @Expression("?.processingTicks == 5")
    @ModifyExpressionValue(method = "tick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private boolean fastBlockFilling(boolean original) {
        return processingTicks == 9;
    }

    // 设定储罐大小为2000mb
    @ModifyArg(
        method = "addBehaviours",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/fluid/SmartFluidTankBehaviour;single(Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;I)Lcom/simibubi/create/foundation/blockEntity/behaviour/fluid/SmartFluidTankBehaviour;"
        )
    )
    private int modifyTankCapacity(int original) {
        if (!AllConfigs.SERVER.SPOUT_DOUBLE_CAPACITY.get()) return original;
        return 2000;
    }

    @WrapOperation(
        method = "whenItemHeld",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/belt/behaviour/TransportedItemStackHandlerBehaviour;handleProcessingOnItem(Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;Lcom/simibubi/create/content/kinetics/belt/behaviour/TransportedItemStackHandlerBehaviour$TransportedResult;)V"
        )
    )
    private void fastOutput(
        TransportedItemStackHandlerBehaviour handler, TransportedItemStack transported,
        TransportedItemStackHandlerBehaviour.TransportedResult processOutput, Operation<Void> original
    ) {
        if (!(handler.blockEntity instanceof BeltBlockEntity belt)) {
            original.call(handler, transported, processOutput);
            return;
        }

        BeltBlockEntity beltBE = belt.getControllerBE();
        if (beltBE == null)
            return;
        BeltInventoryAccessor inv = (BeltInventoryAccessor) beltBE.getInventory();
        if (inv == null)
            return;

        List<TransportedItemStack> output = processOutput.getOutputs();
        transported.stack = output.get(0).stack;
        transported.locked = false;
        if (processOutput.hasHeldOutput()) {
            TransportedItemStack held = processOutput.getHeldOutput();
            // noinspection DataFlowIssue
            if (!held.stack.isEmpty()) {
                held.beltPosition = belt.index + .5f - (inv.isPositive() ? 1 / 512f : -1 / 512f);
                inv.getToInsert().add(held);
            }
        }
        beltBE.notifyUpdate();
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour(this));
    }

    @WrapMethod(method = "onItemReceived")
    private BeltProcessingBehaviour.ProcessingResult matchesTechnology1(
        TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler,
        Operation<BeltProcessingBehaviour.ProcessingResult> original
    ) {
        return CallerContext.getWithContext(this, () -> original.call(transported, handler));
    }

    @WrapMethod(method = "whenItemHeld")
    private BeltProcessingBehaviour.ProcessingResult matchesTechnology2(
        TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler,
        Operation<BeltProcessingBehaviour.ProcessingResult> original
    ) {
        return CallerContext.getWithContext(this, () -> original.call(transported, handler));
    }

    @WrapOperation(
        method = "tick",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/api/behaviour/BlockSpoutingBehaviour;forEach(Ljava/util/function/Consumer;)V"
        )
    )
    private void matchesTechnology(Consumer<? super BlockSpoutingBehaviour> accept, Operation<Void> original) {
        CallerContext.withContext(this, () -> original.call(accept));
    }
}
