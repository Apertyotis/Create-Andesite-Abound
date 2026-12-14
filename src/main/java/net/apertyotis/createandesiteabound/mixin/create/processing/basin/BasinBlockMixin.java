package net.apertyotis.createandesiteabound.mixin.create.processing.basin;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.Iterate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.ParametersAreNonnullByDefault;

@Mixin(value = BasinBlock.class, remap = false)
public abstract class BasinBlockMixin extends Block {

    public BasinBlockMixin(Properties pProperties) {
        super(pProperties);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(@NotNull BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState();
        for (Direction d: Iterate.horizontalDirections) {
            if (BasinBlock.canOutputTo(level, pos, d)) {
                state = state.setValue(BasinBlock.FACING, d);
                break;
            }
        }
        return state;
    }

    @Inject(method = "canOutputTo", at = @At("HEAD"), cancellable = true)
    private static void faucetIgnoreBlock(BlockGetter world, BlockPos basinPos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        BlockPos neighbour = basinPos.relative(direction);
        BlockPos output = neighbour.below();
        BlockState blockState = world.getBlockState(neighbour);

        if (FunnelBlock.isFunnel(blockState)) {
            if (FunnelBlock.getFunnelFacing(blockState) == direction) {
                cir.setReturnValue(false);
                return;
            }
        }

        DirectBeltInputBehaviour behaviour = BlockEntityBehaviour.get(world, output, DirectBeltInputBehaviour.TYPE);
        if (behaviour != null) {
            if (behaviour.blockEntity instanceof BeltBlockEntity belt) {
                cir.setReturnValue(belt.getSpeed() == 0 || belt.getMovementFacing() != direction.getOpposite());
            } else {
                cir.setReturnValue(behaviour.canInsertFromSide(direction));
            }
        } else {
            cir.setReturnValue(false);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    @ParametersAreNonnullByDefault
    public @NotNull BlockState updateShape(BlockState state, Direction side, BlockState otherState, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        if (FunnelBlock.isFunnel(otherState)) {
            Direction facing = state.getValue(BlockStateProperties.FACING_HOPPER);
            if (facing == side && FunnelBlock.getFunnelFacing(otherState) == side) {
                return state.setValue(BlockStateProperties.FACING_HOPPER, Direction.DOWN);
            }
        }
        return super.updateShape(state, side, otherState, level, pos, otherPos);
    }
}
