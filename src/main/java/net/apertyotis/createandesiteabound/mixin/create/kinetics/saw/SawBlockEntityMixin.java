package net.apertyotis.createandesiteabound.mixin.create.kinetics.saw;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.apertyotis.createandesiteabound.AllConfigs;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = SawBlockEntity.class, remap = false)
public abstract class SawBlockEntityMixin {

    // 配方时间固定为80，实际最快需要10tick处理
    @ModifyVariable(
        method = "start",
        at = @At(value = "LOAD"),
        name = "time"
    )
    private int setDefaultTime(int time) {
        if (!AllConfigs.saw_speed_change) return time;
        return 80;
    }

    @Inject(method = "addBehaviours", at = @At("TAIL"))
    private void attachBehaviour(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.add(new OwnerBehaviour((SmartBlockEntity)(Object) this));
    }

    @WrapMethod(method = "getRecipes")
    private List<? extends Recipe<?>> matchesTechnology(Operation<List<? extends Recipe<?>>> original) {
        return CallerContext.getWithContext(this, original::call);
    }
}
