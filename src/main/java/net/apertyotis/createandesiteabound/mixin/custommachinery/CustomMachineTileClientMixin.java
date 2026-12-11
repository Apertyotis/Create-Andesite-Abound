package net.apertyotis.createandesiteabound.mixin.custommachinery;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.frinn.custommachinery.api.machine.MachineTile;
import fr.frinn.custommachinery.common.init.CustomMachineTile;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = CustomMachineTile.class, remap = false)
public abstract class CustomMachineTileClientMixin extends MachineTile {
    @Shadow
    public abstract ResourceLocation getId();

    public CustomMachineTileClientMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @WrapMethod(method = "setId")
    private void updateClientWhenChanged(ResourceLocation id, Operation<Void> original) {
        ResourceLocation old = getId();
        original.call(id);
        if (!getId().equals(old))
            refreshClientData();
    }
}
