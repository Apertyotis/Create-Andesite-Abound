package net.apertyotis.createandesiteabound.mixin.minecraft.recipe;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.apertyotis.createandesiteabound.content.research.data.ResearchData;
import net.apertyotis.createandesiteabound.foundation.CallerContext;
import net.apertyotis.createandesiteabound.foundation.OwnerBehaviour;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Mixin(RecipeManager.class)
public abstract class RecipeManagerMixin {
    @WrapMethod(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;")
    private Optional<Recipe<?>> matchesTechnology(
        RecipeType<Recipe<?>> type, Container wrapper, Level level, Operation<Optional<Recipe<?>>> original
    ) {
        return original.call(type, wrapper, level).filter(recipe -> {
            if (CallerContext.CONTEXT.get() instanceof SmartBlockEntity be) {
                OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
                UUID owner = behaviour == null ? null : behaviour.getOwner();
                return ResearchData.canExecuteRecipe(level, owner, recipe.getId());
            } else if (CallerContext.CONTEXT.get() instanceof Player player) {
                return ResearchData.canExecuteRecipe(level, player.getUUID(), recipe.getId());
            }
            return true;
        });
    }

    @WrapMethod(method = "getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;Lnet/minecraft/resources/ResourceLocation;)Ljava/util/Optional;")
    private Optional<Pair<ResourceLocation, Recipe<?>>> matchesTechnology(
        RecipeType<Recipe<?>> type, Container wrapper, Level level, ResourceLocation lastRecipe,
        Operation<Optional<Pair<ResourceLocation, Recipe<?>>>> original
    ) {
        return original.call(type, wrapper, level, lastRecipe).filter(recipe -> {
            if (CallerContext.CONTEXT.get() instanceof SmartBlockEntity be) {
                OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
                UUID owner = behaviour == null ? null : behaviour.getOwner();
                return ResearchData.canExecuteRecipe(level, owner, recipe.getSecond().getId());
            } else if (CallerContext.CONTEXT.get() instanceof Player player) {
                return ResearchData.canExecuteRecipe(level, player.getUUID(), recipe.getSecond().getId());
            }
            return true;
        });
    }

    @WrapOperation(
        method = "getRecipesFor",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"
        )
    )
    private Stream<Recipe<?>> matchesTechnology(
        Stream<Recipe<?>> instance, Predicate<Recipe<?>> predicate, Operation<Stream<Recipe<?>>> original
    ) {
        if (CallerContext.CONTEXT.get() instanceof SmartBlockEntity be) {
            OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
            UUID owner = behaviour == null ? null : behaviour.getOwner();
            predicate = predicate.and(recipe -> ResearchData.canExecuteRecipe(be.getLevel(), owner, recipe.getId()));
        } else if (CallerContext.CONTEXT.get() instanceof Player player) {
            predicate = predicate.and(recipe -> ResearchData.canExecuteRecipe(player.level(), player.getUUID(), recipe.getId()));
        }
        return original.call(instance, predicate);
    }

    @WrapOperation(
        method = "getAllRecipesFor",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/List;copyOf(Ljava/util/Collection;)Ljava/util/List;"
        )
    )
    private List<Recipe<?>> matchesTechnology(Collection<Recipe<?>> instance, Operation<List<Recipe<?>>> original) {
        if (CallerContext.CONTEXT.get() instanceof SmartBlockEntity be && be.getLevel() != null) {
            OwnerBehaviour behaviour = be.getBehaviour(OwnerBehaviour.TYPE);
            UUID owner = behaviour == null ? null : behaviour.getOwner();
            return instance.stream()
                .filter(recipe -> ResearchData.canExecuteRecipe(be.getLevel(), owner, recipe.getId()))
                .toList();
        } else if (CallerContext.CONTEXT.get() instanceof Player player) {
            return instance.stream()
                .filter(recipe -> ResearchData.canExecuteRecipe(player.level(), player.getUUID(), recipe.getId()))
                .toList();
        } else {
            return original.call(instance);
        }
    }
}
