package net.apertyotis.createandesiteabound.content.ponder;

import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSetMultimap;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.Event;

@SuppressWarnings("unused")
public final class PonderExclusionEvent extends Event {
    private final ImmutableSet.Builder<ResourceLocation> items = ImmutableSet.builder();
    private final ImmutableSetMultimap.Builder<ResourceLocation, ResourceLocation> scenes =
        ImmutableSetMultimap.builder();

    PonderExclusionEvent() {}

    // 隐藏指定物品所有思索场景
    public void hide(ResourceLocation item) {
        items.add(item);
    }

    // 隐藏指定物品指定蓝图的思索场景
    public void hide(ResourceLocation item, ResourceLocation schematic) {
        scenes.put(item, schematic);
    }

    PonderVisibility.Rules build() {
        return new PonderVisibility.Rules(items.build(), scenes.build());
    }
}
