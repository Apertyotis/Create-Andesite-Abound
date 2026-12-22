package net.apertyotis.createandesiteabound.mixin.create.fluids.hosePulley;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.fluids.hosePulley.HosePulleyFluidHandler;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HosePulleyFluidHandler.class, remap = false)
public abstract class HosePulleyFluidHandlerMixin {

    // 一次性输入超出 1000mB 时，模拟分支的填充量计算错误
    @ModifyExpressionValue(
        method = "fill",
        at = @At(
            value = "INVOKE",
            target = "Lcom/simibubi/create/foundation/fluid/SmartFluidTank;fill(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)I",
            ordinal = 0
        )
    )
    private int fillAmount(int original, @Local(name = "deposited") boolean deposited) {
        return original + (deposited ? 1000 : 0);
    }

    /**
     * 阻止对软管滑轮抽取 FluidStack.EMPTY<br>
     * 详见 Create PR <a href="https://github.com/Creators-of-Create/Create/pull/10055">#10055</a>
     */
    @Inject(method = "drainInternal", at = @At("HEAD"), cancellable = true)
    private void preventDrainEmpty(
        int maxDrain, FluidStack resource, IFluidHandler.FluidAction action, CallbackInfoReturnable<FluidStack> cir
    ) {
        if (maxDrain <= 0 || (resource != null && resource.isEmpty()))
            cir.setReturnValue(FluidStack.EMPTY);
    }
}