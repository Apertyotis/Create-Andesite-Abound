package net.apertyotis.createandesiteabound.content.lid;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.utility.VecHelper;
import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public class PotLidBlockEntity extends BasinOperatingBlockEntity {

    private static final Object RECIPE_CACHE_KEY = new Object();

    private boolean running;
    private int processingTime;

    public PotLidBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.add(new OwnerBehaviour(this));
    }

    @Override
    protected void write(CompoundTag compound, boolean clientPacket) {
        super.write(compound, clientPacket);
        compound.putInt("ProcessingTime", processingTime);
        compound.putBoolean("Running", running);
    }

    @Override
    protected void read(CompoundTag compound, boolean clientPacket) {
        super.read(compound, clientPacket);
        processingTime = compound.getInt("ProcessingTime");
        running = compound.getBoolean("Running");
    }

    @Override
    public void tick() {
        super.tick();
        if (running) {
            // noinspection DataFlowIssue
            if (level.isClientSide) {
                renderParticles();
            } else if (--processingTime <= 0) {
                running = false;
                applyBasinRecipe();
            }
        }
    }

    @Override
    protected boolean isRunning() {
        return running;
    }

    @Override
    protected void onBasinRemoved() {
        running = false;
        processingTime = 0;
    }

    @Override
    protected <C extends Container> boolean matchStaticFilters(Recipe<C> recipe) {
        return recipe.getType() == AllRecipeTypes.MELTING.getType();
    }

    @Override
    protected Object getRecipeCacheKey() {
        return RECIPE_CACHE_KEY;
    }

    @Override
    protected Optional<BasinBlockEntity> getBasin() {
        if (level == null)
            return Optional.empty();
        BlockEntity basin = level.getBlockEntity(worldPosition.below());
        if (!(basin instanceof BasinBlockEntity))
            return Optional.empty();
        return Optional.of((BasinBlockEntity) basin);
    }

    @Override
    protected boolean updateBasin() {
        if (isRunning())
            return true;
        if (level == null || level.isClientSide)
            return true;
        if (getBasin().filter(BasinBlockEntity::canContinueProcessing).isEmpty())
            return true;

        List<Recipe<?>> recipes = getMatchingRecipes();
        if (recipes.isEmpty())
            return true;
        currentRecipe = recipes.get(0);
        startProcessingBasin();
        sendData();
        return true;
    }

    @Override
    public void startProcessingBasin() {
        if (!running || processingTime <= 0) {
            if (currentRecipe instanceof ProcessingRecipe<?> recipe) {
                super.startProcessingBasin();
                processingTime = recipe.getProcessingDuration();
                running = true;
            } else {
                currentRecipe = null;
                processingTime = 0;
                running = false;
            }
        }
    }

    @Override
    public boolean continueWithPreviousRecipe() {
        if (currentRecipe instanceof ProcessingRecipe<?> recipe) {
            processingTime = recipe.getProcessingDuration();
            running = true;
        }
        return super.continueWithPreviousRecipe();
    }

    private void renderParticles() {
        // noinspection DataFlowIssue
        float angle = level.random.nextFloat() * 360.0F;
        Vec3 offset = new Vec3(0, 0, 0.25);
        offset = VecHelper.rotate(offset, angle, Direction.Axis.Y);
        Vec3 target = VecHelper.rotate(offset, -25, Direction.Axis.Y).add(0, .5, 0);
        Vec3 center = offset.add(Vec3.atBottomCenterOf(worldPosition));
        target = VecHelper.offsetRandomly(target.subtract(offset), level.random, 0.0078125F);
        level.addParticle(
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.LAVA.defaultBlockState()),
            center.x, center.y + 0.3, center.z, target.x, target.y, target.z);
    }
}
