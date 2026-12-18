package io.github.SanWhite0.archessential.alchemy;

import net.minecraftforge.common.ForgeConfigSpec;
import java.util.List;

public final class AlchemyConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec.IntValue CAPACITY = B.defineInRange("aspectCapacityPerType", 1024, 64, 16000);
    public static final ForgeConfigSpec.IntValue MANA_CAPACITY = B.defineInRange("manaCapacity", 8000, 100, 30000);
    public static final ForgeConfigSpec.IntValue CRUCIBLE_FLUID_CAPACITY =
            B.defineInRange("crucibleFluidCapacity", 18000, 1000, 1000000);
    public static final ForgeConfigSpec.IntValue CRUCIBLE_TIME = B.defineInRange("crucibleTicks", 160, 20, 12000);
    public static final ForgeConfigSpec.IntValue DISTILLER_TIME = B.defineInRange("distillerTicks", 80, 20, 12000);
    public static final ForgeConfigSpec.IntValue TURBULENCE = B.defineInRange("crucibleAccidentThreshold", 100, 20, 1000);
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> HOT_SOURCES =
            B.comment("Tagged heat sources in this list build turbulence; ordinary campfires are stable.")
             .defineListAllowEmpty("strongHeatSources", List.of("minecraft:lava", "minecraft:fire",
                     "minecraft:soul_fire", "minecraft:magma_block"), value -> value instanceof String);
    public static final ForgeConfigSpec.DoubleValue MANA_RESTORE = B.defineInRange("restorationFraction", 0.35, 0.01, 1.0);
    public static final ForgeConfigSpec.IntValue REMEDY_COOLDOWN = B.defineInRange("restorationCooldownTicks", 240, 0, 24000);
    public static final ForgeConfigSpec.BooleanValue REQUIRE_RESEARCH = B.define("requireResearch", true);
    public static final ForgeConfigSpec SPEC = B.build();
    private AlchemyConfig() {}
}
