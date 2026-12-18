package net.apertyotis.createandesiteabound.content.transform;

import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@Mod.EventBusSubscriber(modid = MOD_ID)
public class TransformingRecipeManager implements ResourceManagerReloadListener {
    public static final TransformingRecipeManager SERVER_INSTANCE = new TransformingRecipeManager();
    public static final TransformingRecipeManager CLIENT_INSTANCE = new TransformingRecipeManager();

    private boolean dirty = true;

    private final Map<Item, List<TransformingRecipe>> from2recipes = new IdentityHashMap<>();
    private final Map<Item, TransformingRecipe> to2Recipe = new IdentityHashMap<>();

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(SERVER_INSTANCE);
    }

    @Override
    public void onResourceManagerReload(@NotNull ResourceManager manager) {
        setDirty();
    }

    public void setDirty() {
        dirty = true;
    }

    private void init(Level level) {
        if (!dirty)
            return;
        dirty = false;
        from2recipes.clear();
        to2Recipe.clear();
        List<TransformingRecipe> recipes = level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.TRANSFORMING.getType());
        for (TransformingRecipe recipe: recipes) {
            if (recipe.from != null && recipe.from != Items.AIR) {
                from2recipes.computeIfAbsent(recipe.from, k -> new ArrayList<>())
                    .add(recipe);
            }
            for (Item to: recipe.to) {
                if (to != Items.AIR)
                    to2Recipe.put(to, recipe);
            }
        }
        Comparator<TransformingRecipe> comparator = Comparator
            .comparing((TransformingRecipe r) -> r.groupName)
            .thenComparing(r -> r.id);
        for (List<TransformingRecipe> list: from2recipes.values()) {
            list.sort(comparator);
        }
    }

    public static TransformingRecipeManager getInstance(Level level) {
        TransformingRecipeManager manager = level instanceof ServerLevel ? SERVER_INSTANCE : CLIENT_INSTANCE;
        manager.init(level);
        return manager;
    }

    public static List<TransformingRecipe> getRecipes(Level level, Item from) {
        List<TransformingRecipe> recipes = getInstance(level).from2recipes.get(from);
        return recipes == null ? Collections.emptyList() : recipes;
    }

    public static @Nullable TransformingRecipe getRecipe(Level level, Item to) {
        return getInstance(level).to2Recipe.get(to);
    }
}
