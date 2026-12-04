package net.apertyotis.createandesiteabound.content.research.data;

import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@Mod.EventBusSubscriber(modid = MOD_ID, value = Dist.DEDICATED_SERVER)
public class TechTreeManager implements ResourceManagerReloadListener {

    public static final TechTreeManager SERVER_INSTANCE = new TechTreeManager();
    public static final TechTreeManager CLIENT_INSTANCE = new TechTreeManager();

    private List<Node> rootNodes;
    private Map<ResourceLocation, Node> research2node;
    private Map<ResourceLocation, ResourceLocation> recipe2research;
    private boolean dirty = true;

    public static TechTreeManager getInstance(@NotNull Level level) {
        TechTreeManager instance = level instanceof ServerLevel ? SERVER_INSTANCE : CLIENT_INSTANCE;
        instance.init(level);
        return instance;
    }

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(SERVER_INSTANCE);
    }

    @Override
    public void onResourceManagerReload(@NotNull ResourceManager manager) {
        setDirty();
        ResearchData.onReload();
    }

    public void setDirty() {
        dirty = true;
    }

    private void init(Level level) {
        if (!dirty)
            return;
        dirty = false;
        rootNodes = new ArrayList<>();
        research2node = new HashMap<>();
        recipe2research = new HashMap<>();
        List<ResearchRecipe> recipes = CallerContext.getWithContext(0,
            () -> level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.RESEARCH.type()));
        for(ResearchRecipe recipe: recipes) {
            Node node = new Node();
            research2node.put(recipe.id, node);
            node.recipe = recipe;
            for (ResourceLocation id: recipe.contents) {
                recipe2research.put(id, recipe.id);
            }
        }
        for (ResearchRecipe recipe: recipes) {
            Node node = research2node.get(recipe.id);
            if (recipe.dependencies.isEmpty()) {
                rootNodes.add(node);
            } else for (ResourceLocation id: recipe.dependencies) {
                Node parent = research2node.get(id);
                if (parent != null) {
                    node.addParent(parent);
                    parent.addChild(node);
                }
            }
        }
    }

    public static @Nullable List<Node> getRootNodes(Level level) {
        TechTreeManager instance = getInstance(level);
        return instance.rootNodes;
    }

    public static @Nullable ResourceLocation belongsToWhichResearch(Level level, ResourceLocation id) {
        TechTreeManager instance = getInstance(level);
        return instance.recipe2research.get(id);
    }

    public static @Nullable Node getTechNode(Level level, ResourceLocation id) {
        TechTreeManager instance = getInstance(level);
        return instance.research2node.get(id);
    }

    public static boolean isValidTech(Level level, ResourceLocation id) {
        Node node = getTechNode(level, id);
        return node != null;
    }

    public static class Node {
        public List<Node> parents;
        public List<Node> children;
        public ResearchRecipe recipe;

        public void addParent(Node node) {
            if (parents == null)
                parents = new ArrayList<>();
            parents.add(node);
        }

        public void addChild(Node node) {
            if (children == null)
                children = new ArrayList<>();
            children.add(node);
        }
    }
}
