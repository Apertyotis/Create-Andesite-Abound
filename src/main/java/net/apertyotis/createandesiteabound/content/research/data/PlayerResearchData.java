package net.apertyotis.createandesiteabound.content.research.data;

import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;


public class PlayerResearchData {
    final Map<ResourceLocation, ResearchProgress> research = new HashMap<>();

    @SuppressWarnings("removal")
    public static PlayerResearchData deserialize(CompoundTag compoundTag) {
        PlayerResearchData data = new PlayerResearchData();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        ListTag list = compoundTag.getList("Data", Tag.TAG_COMPOUND);
        for (Tag tag: list) {
            ResourceLocation id = new ResourceLocation(((CompoundTag) tag).getString("id"));
            Optional<? extends Recipe<?>> recipe = server.overworld().getRecipeManager().byKey(id);
            if (recipe.isPresent() && recipe.get() instanceof ResearchRecipe researchRecipe) {
                ResearchProgress progress = ResearchProgress.deserialize((CompoundTag) tag, researchRecipe);
                data.research.put(id, progress);
            }
        }
        return data;
    }

    public CompoundTag serialize(CompoundTag tag) {
        ListTag list = new ListTag();
        for (var entry: research.entrySet()) {
            CompoundTag researchTag = entry.getValue().serialize(new CompoundTag());
            tag.putString("id", entry.getKey().toString());
            list.add(researchTag);
        }
        tag.put("Data", list);
        return tag;
    }
}
