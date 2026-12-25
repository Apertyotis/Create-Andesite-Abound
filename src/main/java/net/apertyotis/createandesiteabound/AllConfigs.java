package net.apertyotis.createandesiteabound;

import net.apertyotis.createandesiteabound.content.research.client.TechTreeLayout;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import org.apache.commons.lang3.tuple.Pair;

@Mod.EventBusSubscriber(modid = CreateAndesiteAbound.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class AllConfigs {
    public static final Server SERVER;
    public static final ForgeConfigSpec SERVER_SPEC;
    public static ModConfig serverConfig;
    public static final Client CLIENT;
    public static final ForgeConfigSpec CLIENT_SPEC;
    public static ModConfig clientConfig;

    static {
        // 构造配置
        Pair<Server, ForgeConfigSpec> commonPair = (new ForgeConfigSpec.Builder()).configure(Server::new);
        SERVER = commonPair.getLeft();
        SERVER_SPEC = commonPair.getRight();

        Pair<Client, ForgeConfigSpec> clientPair = (new ForgeConfigSpec.Builder()).configure(Client::new);
        CLIENT = clientPair.getLeft();
        CLIENT_SPEC = clientPair.getRight();
    }

    // server 配置定义
    public static class Server {
        public final ForgeConfigSpec.BooleanValue BELT_FUNNEL_DETECTION_TWEAK;
        public final ForgeConfigSpec.BooleanValue SPOUT_DOUBLE_CAPACITY;
        public final ForgeConfigSpec.BooleanValue ALWAYS_ALLOW_FLYING;
        public final ForgeConfigSpec.BooleanValue HEURISTIC_ROTATION;
        public final ForgeConfigSpec.BooleanValue NO_DEPOT_OVERFLOW_DROP;
        public final ForgeConfigSpec.BooleanValue REPLACE_ANY_FLOWING_FLUID;
        public final ForgeConfigSpec.BooleanValue DISABLE_DIG_SPEED_PENALTY;
        public final ForgeConfigSpec.BooleanValue DONT_COMPARE_ITEM_CAPABILITY;
        public final ForgeConfigSpec.BooleanValue BETTER_PSI_ON_CARRIAGE;
        public final ForgeConfigSpec.BooleanValue PLAYER_CAN_BREATH;
        public final ForgeConfigSpec.BooleanValue HACHIMI_GLUE;
        public final ForgeConfigSpec.BooleanValue PIPE_FLOW_COLLISION;
        public final ForgeConfigSpec.IntValue HOSE_PULLEY_SOUND_COOLDOWN;
        public final ForgeConfigSpec.IntValue ITEM_ENTITY_LIFESPAN;
        public final ForgeConfigSpec.BooleanValue NONNULL_FLUID_VESSEL_STACKABLE;
        public final ForgeConfigSpec.IntValue FLUID_VESSEL_CAPACITY;
        public final ForgeConfigSpec.IntValue FLUID_MACHINE_CAPACITY;
        public final ForgeConfigSpec.BooleanValue EASY_BELT;
        public final ForgeConfigSpec.BooleanValue VOID_BURNING;
        public final ForgeConfigSpec.IntValue FAN_PASSIVE_GENERATION;
        public final ForgeConfigSpec.IntValue FAN_ACTIVE_GENERATION;

        Server(ForgeConfigSpec.Builder builder) {
            builder.comment("Behaviour Tweaks").push("tweaks");
            BELT_FUNNEL_DETECTION_TWEAK = builder
                .comment("Allows funnels to extract items positioned exactly at the center of a belt.")
                .comment("Previously, funnels could only extract items past the center.")
                .comment("When a opposing funnel blocks items at the center, all side-facing belt funnels stop extracting, which is unintuitive.")
                .define("belt_funnel_detection_tweak", true);
            SPOUT_DOUBLE_CAPACITY = builder
                .comment("Set the spout's fluid capacity to 2000 mB.")
                .define("spout_double_capacity", true);
            ALWAYS_ALLOW_FLYING = builder
                .comment("Allow all players flying.")
                .define("always_allow_flying",true);
            HEURISTIC_ROTATION = builder
                .comment("Allow rotation for blocks without a custom rotate implementation.")
                .comment("Many mod authors do not override rotate and mirror when adding directional blocks.")
                .comment("As a result, vanilla structure block placement and Create schematic printing are unable to correctly rotate these blocks.")
                .comment("Enabling this feature automatically detects common facing properties and applies rotation/mirror.")
                .define("heuristic_rotation", true);
            NO_DEPOT_OVERFLOW_DROP = builder
                .comment("Prevent the depot from dropping overflow items.")
                .comment("For example when it accumulates too many processing outputs.")
                .comment("Or when an Ejector cannot merge received item stacks.")
                .define("no_depot_overflow_drop", true);
            REPLACE_ANY_FLOWING_FLUID = builder
                .comment("Allow pumps to replace any flowing fluid, ignoring the fluid type.")
                .define("replace_any_flowing_fluid", true);
            DISABLE_DIG_SPEED_PENALTY = builder
                .comment("When players are in the air or water, they will no longer be subject to a five-time increase in digging time penalty")
                .define("disable_dig_speed_penalty", true);
            DONT_COMPARE_ITEM_CAPABILITY = builder
                .comment("Prevent forge initializing the item capabilities when comparing item stacks.")
                .define("dont_compare_item_capability", true);
            BETTER_PSI_ON_CARRIAGE = builder
                .comment("PSIs on trains are now only activated when the train arrives at a station.")
                .define("better_psi_on_carriage", true);
            PLAYER_CAN_BREATH = builder
                .comment("Player won't drown underwater or suffocate in wall.")
                .define("player_can_breath", true);
            HACHIMI_GLUE = builder
                .comment("Make super glue as convenient as honey glue from Aeronautic.")
                .define("hachimi_glue", true);
            ITEM_ENTITY_LIFESPAN = builder
                .comment("Override the lifespan of Item Entities created from non-player drops.")
                .defineInRange("item_entity_lifespan", 1200, 0, Integer.MAX_VALUE);
            PIPE_FLOW_COLLISION = builder
                .define("pipe_flow_collision", true);
            HOSE_PULLEY_SOUND_COOLDOWN = builder
                .defineInRange("hose_pulley_sound_cooldown", 10, 0, Integer.MAX_VALUE);
            EASY_BELT = builder
                .comment("Allow belts to operate without requiring a power source.")
                .define("easy_belt", true);
            VOID_BURNING = builder
                .comment("Blaze Burner will use the Void as fuel.")
                .define("void_burning", true);
            FAN_PASSIVE_GENERATION = builder
                .comment("A downward Encased Fan upon any Boiler Heater will provide stress capacity.")
                .defineInRange("fan_passive_generation", 2048, 0, Integer.MAX_VALUE);
            FAN_ACTIVE_GENERATION = builder
                .comment("A downward Encased Fan upon any Boiler Heater will provide stress capacity.")
                .defineInRange("fan_active_generation", 2048, 0, Integer.MAX_VALUE);
            builder.pop();

            builder.comment("Fluid Filling&Emptying").push("fluid");
            NONNULL_FLUID_VESSEL_STACKABLE = builder
                .define("nonnull_fluid_vessel_stackable", false);
            FLUID_VESSEL_CAPACITY = builder
                .defineInRange("fluid_vessel_capacity", 16, 1, 256);
            FLUID_MACHINE_CAPACITY = builder
                .defineInRange("fluid_machine_capacity", 9, 1, 256);
            builder.pop();
        }
    }

    public static class Client {
        public final ForgeConfigSpec.BooleanValue KEEP_FLYING_ON_GROUND;
        public final ForgeConfigSpec.IntValue TOOLBELT_HOLD_DELAY;
        public final ForgeConfigSpec.IntValue TOOLBELT_ANIMATION_TICKS;
        public final ForgeConfigSpec.BooleanValue QUICK_UNEQUIP_ITEMS;
        public final ForgeConfigSpec.IntValue MAX_SCHEMATIC_RENDER_VOLUME;
        public final ForgeConfigSpec.IntValue RESEARCH_ORDER_MAGIC_NUMBER;
        public final ForgeConfigSpec.BooleanValue SHOW_TRANSFORMING_HISTORY;
        public final ForgeConfigSpec.BooleanValue JEI_FILLING_EMPTYING_RECIPE_GEN;

        Client(ForgeConfigSpec.Builder builder) {
            KEEP_FLYING_ON_GROUND = builder
                .comment("Prevents players from automatically exiting flight mode when touching the ground.")
                .define("keep_flying_on_ground", true);
            TOOLBELT_HOLD_DELAY = builder
                .comment("Ticks the toolbelt hotkey must be held before activating.")
                .comment("By the way, this key is blocked while holding a schematic.")
                .defineInRange("toolbelt_hold_delay", 3, 0, 100);
            TOOLBELT_ANIMATION_TICKS = builder
                .comment("Duration of the Toolbelt opening animation.")
                .comment("Set to 0 to open instantly. (Vanilla: 10)")
                .defineInRange("toolbelt_animation_ticks", 2, 0, 100);
            QUICK_UNEQUIP_ITEMS = builder
                .comment("Short-press the toolbelt hotkey to quickly unequip items without opening the toolbox.")
                .define("quick_unequip_items", true);
            MAX_SCHEMATIC_RENDER_VOLUME = builder
                .comment("Show only the outline above this schematic volume (width x height x depth). Set to 0 for outlines only.")
                .defineInRange("max_schematic_render_volume", 10000, 0, Integer.MAX_VALUE);
            RESEARCH_ORDER_MAGIC_NUMBER = builder
                .comment("Random seed for technology tree ordering.")
                .defineInRange("research_order_magic_number", 0, Integer.MIN_VALUE, Integer.MAX_VALUE);
            SHOW_TRANSFORMING_HISTORY = builder
                .comment("Show Transforming History")
                .define("show_transforming_history", true);
            JEI_FILLING_EMPTYING_RECIPE_GEN = builder
                .comment("If enabled, a branch of meaningless filling and emptying recipes will be automatically generated in Create JEI.")
                .define("jei_filling_emptying_recipe_gen", false);
        }
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() == SERVER_SPEC) {
            serverConfig = event.getConfig();
        } else if (event.getConfig().getSpec() == CLIENT_SPEC) {
            clientConfig = event.getConfig();
            TechTreeLayout.setDirty();
        }
    }

    @SubscribeEvent
    static void onReload(final ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SERVER_SPEC) {
            serverConfig = event.getConfig();
        } else if (event.getConfig().getSpec() == CLIENT_SPEC) {
            clientConfig = event.getConfig();
            TechTreeLayout.setDirty();
        }
    }
}
