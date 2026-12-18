package net.apertyotis.createandesiteabound;

import com.simibubi.create.content.processing.recipe.ProcessingRecipeSerializer;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.apertyotis.createandesiteabound.content.burner.LiquidBurningRecipeSerializer;
import net.apertyotis.createandesiteabound.content.lid.PotCookingRecipe;
import net.apertyotis.createandesiteabound.content.research.recipe.ResearchRecipeSerializer;
import net.apertyotis.createandesiteabound.content.transform.TransformingRecipeSerializer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.Locale;
import java.util.function.Supplier;

import static net.apertyotis.createandesiteabound.CreateAndesiteAbound.MOD_ID;

@SuppressWarnings("removal")
public enum AllRecipeTypes implements IRecipeTypeInfo {
    LIQUID_BURNING(LiquidBurningRecipeSerializer::new),
    MELTING(() -> new ProcessingRecipeSerializer<>(PotCookingRecipe::new)),
    RESEARCH(ResearchRecipeSerializer::new),
    TRANSFORMING(TransformingRecipeSerializer::new);

    private final ResourceLocation id;
    private final RegistryObject<RecipeSerializer<?>> serializer;
    private final RegistryObject<RecipeType<?>> type;

    AllRecipeTypes(Supplier<? extends RecipeSerializer<?>> factory) {
        String name = name().toLowerCase(Locale.ROOT);
        id = new ResourceLocation(MOD_ID, name);
        type = Registers.TYPE_REGISTER.register(name, () -> RecipeType.simple(id));
        serializer = Registers.SERIALIZER_REGISTER.register(name, factory);
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends RecipeSerializer<?>> T getSerializer() {
        return (T) serializer.get();
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T extends RecipeType<?>> T getType() {
        return (T) type.get();
    }

    public static void register(IEventBus modEventBus) {
        Registers.SERIALIZER_REGISTER.register(modEventBus);
        Registers.TYPE_REGISTER.register(modEventBus);
    }

    private static class Registers {
        private static final DeferredRegister<RecipeSerializer<?>> SERIALIZER_REGISTER = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, MOD_ID);
        private static final DeferredRegister<RecipeType<?>> TYPE_REGISTER = DeferredRegister.create(Registries.RECIPE_TYPE, MOD_ID);
    }
}
