package net.apertyotis.createandesiteabound.content.research.data;

import net.apertyotis.createandesiteabound.AllRecipeTypes;
import net.apertyotis.createandesiteabound.CreateAndesiteAbound;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipe;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.thread.SidedThreadGroups;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.annotation.ParametersAreNonnullByDefault;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = CreateAndesiteAbound.MOD_ID)
public class TechTreeManager extends SimplePreparableReloadListener<Object> {

    public static final TechTreeManager INSTANCE = new TechTreeManager();

    private List<Node> rootNodes;
    private Map<ResourceLocation, Node> research2node;
    private Map<ResourceLocation, ResourceLocation> recipe2research;
    private boolean dirty = true;

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    @ParametersAreNonnullByDefault
    protected @NotNull Object prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        return 0;
    }

    @Override
    @ParametersAreNonnullByDefault
    protected void apply(Object ignored, ResourceManager resourceManager, ProfilerFiller profiler) {
        dirty = true;
        ResearchData.onReload();
    }

    public void init() {
        if (!dirty)
            return;
        dirty = false;
        if (Thread.currentThread().getThreadGroup() != SidedThreadGroups.SERVER)
            return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null)
            return;
        rootNodes = new ArrayList<>();
        research2node = new HashMap<>();
        recipe2research = new HashMap<>();
        List<ResearchRecipe> recipes = CallerContext.getWithContext(0,
            () -> server.getRecipeManager().getAllRecipesFor(AllRecipeTypes.RESEARCH.type()));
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

    public @Nullable List<Node> getRootNodes() {
        init();
        return rootNodes;
    }

    public @Nullable ResourceLocation belongsToWhichResearch(ResourceLocation id) {
        init();
        return recipe2research.get(id);
    }

    public @Nullable Node getTechNode(ResourceLocation id) {
        init();
        return research2node.get(id);
    }

    public boolean isValidTech(ResourceLocation id) {
        Node node = getTechNode(id);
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
