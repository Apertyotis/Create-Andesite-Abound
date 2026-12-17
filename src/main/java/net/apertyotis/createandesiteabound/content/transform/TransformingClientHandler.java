package net.apertyotis.createandesiteabound.content.transform;

import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;

public class TransformingClientHandler {

    public static void openMenu() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (mc.level == null || player == null || mc.screen != null)
            return;

        Item held = player.getMainHandItem().getItem();
        if (held == Items.AIR)
            return;

        int slot = player.getInventory().selected;
        List<TransformingRecipe> fromRecipes = TransformingRecipeManager.getRecipes(mc.level, held);
        if (!fromRecipes.isEmpty()) {
            mc.setScreen(new TransformingScreen(fromRecipes, null, held, slot));
            return;
        }

        TransformingRecipe reverseRecipe = TransformingRecipeManager.getRecipe(mc.level, held);
        if (reverseRecipe == null || !ResearchData.canExecuteRecipe(mc.level, player.getUUID(), reverseRecipe.id))
            return;

        List<TransformingRecipe> mainRecipes = TransformingRecipeManager.getRecipes(mc.level, reverseRecipe.from);
        if (mainRecipes.isEmpty())
            return;
        mc.setScreen(new TransformingScreen(mainRecipes, reverseRecipe, held, slot));
    }
}
