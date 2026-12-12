package net.apertyotis.createandesiteabound.foundation;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.apertyotis.createandesiteabound.mixin.create.foundation.blockEntity.FilteringBehaviourAccessor;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

public class FilterItemHelper {
    public static boolean testWithBasin(BasinBlockEntity basin, ProcessingRecipe<?> recipe) {
        if (recipe.getRollableResults().size() + recipe.getFluidResults().size() <= 0)
            return false;

        FilteringBehaviour filter = basin.getFilter();
        if (filter == null)
            return false;
        FilterItemStack filterItem = ((FilteringBehaviourAccessor) filter).getFilterItemStack();

        boolean isWhitelist = true;
        boolean isAttributeFilter = false;
        if (filterItem instanceof FilterItemStack.ListFilterItemStack listFilter) {
            if (listFilter.isBlacklist)
                isWhitelist = false;
        } else if (filterItem instanceof FilterItemStack.AttributeFilterItemStack attributeFilter) {
            isAttributeFilter = true;
            if (attributeFilter.whitelistMode == FilterItemStack.AttributeFilterItemStack.WhitelistMode.BLACKLIST)
                isWhitelist = false;
        }

        for (ItemStack stack: recipe.getRollableResultsAsItemStacks()) {
            boolean test = filter.test(stack);
            // 白名单下匹配任意可接受物品
            if (test && isWhitelist)
                return true;
            // 黑名单下拒绝任意需拒绝物品
            if (!test && !isWhitelist)
                return false;
        }

        if (!isAttributeFilter) {
            for (FluidStack stack: recipe.getFluidResults()) {
                boolean test = filter.test(stack);
                if (test && isWhitelist)
                    return true;
                if (!test && !isWhitelist)
                    return false;
            }
        }
        return !isWhitelist;
    }
}
