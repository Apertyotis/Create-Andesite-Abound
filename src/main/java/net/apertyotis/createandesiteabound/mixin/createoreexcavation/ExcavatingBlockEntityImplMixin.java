package net.apertyotis.createandesiteabound.mixin.createoreexcavation;

import com.simibubi.create.foundation.utility.AnimationTickHolder;
import com.tom.createores.block.entity.ExcavatingBlockEntityImpl;
import com.tom.createores.recipe.ExcavatingRecipe;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = ExcavatingBlockEntityImpl.class, remap = false)
public class ExcavatingBlockEntityImplMixin {
    @Shadow
    protected FluidTank fluidTank;

    @Inject(method = "addToGoggleTooltip(Ljava/util/List;Lcom/tom/createores/recipe/ExcavatingRecipe;)V", at = @At("HEAD"), cancellable = true)
    private void showRequiredDrillingFluid(List<Component> tooltip, ExcavatingRecipe rec, CallbackInfo ci) {
        ci.cancel();
        if (rec.drillingFluid.getRequiredAmount() <= 0)
            return;
        if (rec.drillingFluid.test(fluidTank.getFluid())) {
            if (rec.drillingFluid.getRequiredAmount() > fluidTank.getFluid().getAmount()) {
                tooltip.add(Component.literal("    ")
                    .append(Component.translatable("info.caa.goggle.insuficient_drill_fluid")));
            }
        } else {
            MutableComponent err = Component.literal("    ")
                .append(Component.translatable("info.coe.drill.noFluid"));
            List<FluidStack> fluids = rec.drillingFluid.getMatchingFluidStacks();
            if (!fluids.isEmpty()) {
                FluidStack fluid = fluids.size() == 1 ? fluids.get(0)
                    : fluids.get((AnimationTickHolder.getTicks() /20) % fluids.size());
                if (!fluid.isEmpty())
                    err.append(": ").append(fluid.getDisplayName());
            }
            tooltip.add(err);
        }
    }
}
