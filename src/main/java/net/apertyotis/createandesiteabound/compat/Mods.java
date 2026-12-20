package net.apertyotis.createandesiteabound.compat;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.moddiscovery.ModInfo;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public enum Mods {
    CreateAddition("ModularAccumulatorBlockEntityMixin", "CAArmInteractionsMixin", "EnergyNetworkMixin",
        "TeslaCoilBlockEntityMixin", "TeslaCoilBlockMixin",
        "RollingMillBlockEntityMixin", "RollingMillBlockMixin"),
    Design_Decor("LargeBoilerMixin", "RailingBlockMixin", "LargeBoilerStructureMixin"),
    VintageImprovements(
        "VintageRecipesListMixin",
        "centrifuge.CentrifugeBlockEntityMixin", "centrifuge.CentrifugeBlockMixin", "centrifuge.CentrifugeStructuralBlockEntityMixin", "centrifuge.CentrifugeStructuralBlockMixin",
        "coiling.CoilingBlockEntityMixin", "coiling.CoilingBlockMixin",
        "curving_press.CurvingBehaviourMixin", "curving_press.CurvingPressBlockEntityMixin", "curving_press.CurvingPressBlockMixin",
        "grinder.GrinderBlockEntityMixin", "grinder.GrinderBlockMixin",
        "laser.LaserBeltCallbacksMixin", "laser.LaserBlockEntityAccessor", "laser.LaserBlockEntityMixin", "laser.LaserBlockMixin",
        "lathe.LatheRotatingBlockClientMixin", "lathe.LatheRotatingBlockEntityMixin", "lathe.LatheRotatingBlockMixin",
        "vaccum.PressurizingCategoryMixin", "vaccum.PressurizingRecipeMixin", "vaccum.VacuumChamberBlockEntityMixin", "vaccum.VacuumChamberBlockMixin", "vaccum.VacuumizingCategoryMixin", "vaccum.VacuumizingRecipeMixin",
        "vibration.VibratingTableBlockEntityMixin", "vibration.VibratingTableBlockMixin"
    ),
    CreateLazyTick(),
    Create_Connected("InventoryAccessPortBlockMixin", "InventoryAccessPortBlockEntityMixin"),
    FTBUltimine(),
    Curios(),
    Supplementaries("FaucetBlockTileMixin", "FluidsUtilImplMixin"),
    CreateOreExcavation("ExcavatingBlockEntityMixin", "ExcavatingBlockEntityImplMixin", "ExcavatingCategoryMixin", "MultiblockControllerMixin"),
    CreateDieselGenerators("BasinFermentingCategoryMixin", "BasinLidBlockEntityMixin",
        "BasinLidBlockMixin", "CDGJEIMixin", "DistillationCategoryMixin", "DistillationTankBlockEntityMixin",
        "HugeDieselEngineBlockEntityMixin", "HugeDieselEngineBlockMixin", "PoweredEngineShaftBlockEntityMixin",
        "PoweredEngineShaftBlockMixin", "ShaftBlockMixin", "DistillationControllerItemMixin"),
    SophisticatedBackpacks(),
    BeyondDimensions(),
    CustomMachinery("AbstractRecipeCategoryMixin", "CustomMachineBlockMixin", "CustomMachineTileClientMixin", "RecipeCheckerMixin", "RecipeCheckerAccessor", "MachineRecipeFinderMixin");

    private final String id;
    private final String[] mixins;

    private Boolean loaded;

    private static Map<String, ModInfo> modInfoMap = null;

    Mods() {
        id = name().toLowerCase(Locale.ROOT);
        mixins = null;
    }

    Mods(String... mixins) {
        id = name().toLowerCase(Locale.ROOT);
        this.mixins = mixins;
    }

    // 在 mixin 应用阶段判断 mod 加载信息
    public static ModInfo getModInfo(String id) {
        if (modInfoMap == null) {
            modInfoMap = new HashMap<>();
            for (ModInfo mod: FMLLoader.getLoadingModList().getMods()) {
                modInfoMap.put(mod.getModId(), mod);
            }
        }

        return modInfoMap.get(id);
    }

    public boolean isLoaded() {
        if (loaded == null)
            loaded = getModInfo(id) != null;

        return loaded;
    }

    /**
     * Simple hook to run code if a mod is installed
     * @param toRun will be run only if the mod is loaded
     * @return Optional.empty() if the mod is not loaded, otherwise an Optional of the return value of the given supplier
     */
    public <T> Optional<T> runIfInstalled(Supplier<Supplier<T>> toRun) {
        if (isLoaded())
            return Optional.ofNullable(toRun.get().get());
        return Optional.empty();
    }

    public void executeIfInstalled(Supplier<Runnable> toRun) {
        if (isLoaded())
            toRun.get().run();
    }

    public String[] getMixins() {
        return mixins;
    }

    public String getPath() {
        return id;
    }
}
