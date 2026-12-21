package net.apertyotis.createandesiteabound.mixin.create.fluids;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.FlowSource;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.PipeConnection;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.content.fluids.pipes.StraightPipeBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.content.fluids.FluidChunkManager;
import net.apertyotis.createandesiteabound.content.fluids.FlowEx;
import net.apertyotis.createandesiteabound.content.fluids.FluidTransportBehaviourEx;
import net.apertyotis.createandesiteabound.content.fluids.PipelineHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.Optional;

@Mixin(value = FluidTransportBehaviour.class, remap = false)
public abstract class FluidTransportBehaviourMixin extends BlockEntityBehaviour implements FluidTransportBehaviourEx {
    @Unique
    private BlockPos caa$filterPos;

    @Unique
    private boolean caa$attached = false;

    @Unique
    private boolean caa$needUpdate = false;

    @Unique
    private boolean caa$noSource = false;

    public FluidTransportBehaviourMixin(SmartBlockEntity be) {
        super(be);
    }

    @Unique
    @Override
    public void caa$attachFilterPos(BlockPos pos) {
        if (blockEntity instanceof FluidPipeBlockEntity || blockEntity instanceof StraightPipeBlockEntity) {
            if (caa$attached) {
                if (caa$filterPos != null && !caa$filterPos.equals(pos))
                    caa$filterPos = null;
            } else {
                caa$filterPos = pos;
                caa$attached = true;
            }
        }
    }

    @Unique
    @Override
    public BlockPos caa$getFilterPos() {
        return caa$filterPos;
    }

    @Unique
    @Override
    public void caa$pressureChanged() {
        caa$filterPos = null;
        caa$attached = false;
        caa$noSource = false;
    }

    @Unique
    @Override
    public void caa$scheduleUpdate() {
        caa$needUpdate = true;
    }

    @Inject(method = "initialize", at = @At("TAIL"))
    private void registerFluidPipe(CallbackInfo ci) {
        if (getWorld() instanceof ServerLevel server)
            FluidChunkManager.get(server).registerPipe(getPos());
    }

    @Inject(method = "canPullFluidFrom", at = @At("RETURN"), cancellable = true)
    private void canPullFluidFromWithFilter(
        FluidStack fluid, BlockState state, Direction direction, CallbackInfoReturnable<Boolean> cir
    ) {
        Level level = blockEntity.getLevel();
        if (cir.getReturnValue() && caa$filterPos != null && level != null) {
            if (!FluidChunkManager.isActive(level, caa$filterPos) || !level.isLoaded(caa$filterPos)) {
                cir.setReturnValue(false);
                return;
            }
            if (level.getBlockEntity(caa$filterPos) instanceof SmartBlockEntity otherPipe) {
                FluidTransportBehaviour pipeBehaviour = otherPipe.getBehaviour(FluidTransportBehaviour.TYPE);
                if (pipeBehaviour != null)
                    cir.setReturnValue(pipeBehaviour.canPullFluidFrom(fluid, otherPipe.getBlockState(), direction));
            }
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void resetRuntimeState(CompoundTag nbt, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket)
            return;
        caa$pressureChanged();
        caa$needUpdate = false;
        // An in-place NBT reload of a running pipe won't trigger initialize() again.
        if (getWorld() instanceof ServerLevel server)
            FluidChunkManager.get(server).requestRebuild(getPos());
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void updateChangedConnection(CallbackInfo ci) {
        Level level = getWorld();
        if (level == null || !FluidChunkManager.isActive(level, getPos())) {
            ci.cancel();
            return;
        }
        if (caa$needUpdate) {
            FluidPropagator.propagateChangedPipe(level, getPos(), blockEntity.getBlockState());
            caa$needUpdate = false;
            ci.cancel();
        }
    }

    // The first notifyUpdate in Create's tick only reports reversed flows.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Lcom/simibubi/create/foundation/blockEntity/SmartBlockEntity;notifyUpdate()V", ordinal = 0))
    private void syncReversedFlows(SmartBlockEntity pipe, Operation<Void> original) {
        pipe.sendData();
    }

    @Definition(id = "onServer", local = @Local(type = boolean.class, name = "onServer"))
    @Expression("onServer")
    @ModifyExpressionValue(method = "tick", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1))
    private boolean tickConnections(boolean original, @Cancellable CallbackInfo ci) {
        ci.cancel();
        if (!original || caa$noSource)
            return original;
        // 只 tick 网络源，液流动画传播逻辑移动到流体网络遍历时完成
        FluidTransportBehaviour behaviour = (FluidTransportBehaviour)(Object) this;
        Level world = behaviour.getWorld();
        Collection<PipeConnection> connections = behaviour.interfaces.values();
        boolean changed = false;
        // 缓存管道是否位于源的信息
        boolean noSource = true;
        for (PipeConnection connection: connections) {
            if (connection.comparePressure() >= 0)
                continue;
            Optional<FlowSource> source = ((PipeConnectionAccessor) connection).getSource();
            if (source.isEmpty()) {
                if (!connection.determineSource(world, behaviour.getPos())) {
                    // 让未加载的管道有机会初始化
                    noSource = false;
                    continue;
                }
                source = ((PipeConnectionAccessor) connection).getSource();
            }
            if (source.isPresent() && source.get().isEndpoint()) {
                noSource = false;
                if (caa$filterPos != null && !FluidChunkManager.isActive(world, caa$filterPos))
                    continue;
                changed |= connection.manageFlows(world, behaviour.getPos(), FluidStack.EMPTY, fluid ->
                    behaviour.canPullFluidFrom(fluid, behaviour.blockEntity.getBlockState(), connection.side));
            }
        }
        caa$noSource = noSource;
        if (changed)
            behaviour.blockEntity.sendData();
        return original;
    }

    @Inject(method = "addPressure", at = @At("TAIL"))
    private void onPressureAdded(Direction side, boolean inbound, float pressure, CallbackInfo ci) {
        caa$noSource = false;
    }

    @Unique
    @Override
    public void caa$sourceChanged() {
        caa$noSource = false;
    }

    // Create drops disconnected faces before calling PipeConnection.wipePressure().
    @Inject(method = "wipePressure", at = @At("HEAD"))
    private void invalidateBeforeWipe(CallbackInfo ci) {
        FluidTransportBehaviour behaviour = (FluidTransportBehaviour)(Object) this;
        caa$invalidateFlows();
        if (behaviour.interfaces == null)
            return;
        for (PipeConnection connection : behaviour.interfaces.values()) {
            if (behaviour.canHaveFlowToward(blockEntity.getBlockState(), connection.side))
                continue;
            if (PipelineHelper.hasStoredOpenEnd(connection))
                PipelineHelper.markPipeUnsaved(getWorld(), getPos());
            if (connection.hasNetwork())
                connection.resetNetwork();
        }
    }

    @Unique
    private void caa$invalidateFlows() {
        var interfaces = ((FluidTransportBehaviour)(Object) this).interfaces;
        if (interfaces == null)
            return;
        for (PipeConnection connection : interfaces.values()) {
            PipeConnection.Flow flow = ((PipeConnectionAccessor) connection).getFlow().orElse(null);
            if (flow != null)
                ((FlowEx) flow).caa$invalidateOwners();
        }
    }

    // 网络变化同时清空液流
    @Inject(method = "wipePressure", at = @At("TAIL"))
    private void onNetworkChange(CallbackInfo ci) {
        // Create already calls sendData() in wipePressure().
        for (PipeConnection connection : ((FluidTransportBehaviour)(Object) this).interfaces.values()) {
            if (connection.hasFlow())
                ((PipeConnectionAccessor) connection).setFlow(Optional.empty());
        }
        caa$pressureChanged();
    }

    @Override
    public void unload() {
        if (getWorld() instanceof ServerLevel server)
            FluidChunkManager.get(server).unregisterPipe(getPos());
        caa$invalidateFlows();
        var interfaces = ((FluidTransportBehaviour)(Object) this).interfaces;
        if (interfaces != null)
            interfaces.values().forEach(PipeConnection::resetNetwork);
    }
}
