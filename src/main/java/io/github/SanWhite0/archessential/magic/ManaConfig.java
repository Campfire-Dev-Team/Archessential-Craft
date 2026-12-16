package io.github.SanWhite0.archessential.magic;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/** Server-side balance settings for player and chunk mana. */
public final class ManaConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.IntValue BASE_MANA;
    public static final ForgeConfigSpec.IntValue CHUNK_BASELINE;
    public static final ForgeConfigSpec.IntValue MAX_CHUNK_MANA;
    public static final ForgeConfigSpec.IntValue BASE_REGEN;
    public static final ForgeConfigSpec.IntValue RICH_REGEN_PER_100;
    public static final ForgeConfigSpec.IntValue POOR_REGEN_LOSS_PER_100;
    public static final ForgeConfigSpec.IntValue POOR_MIN_REGEN;
    public static final ForgeConfigSpec SPEC;

    static {
        BUILDER.push("mana");
        BASE_MANA = BUILDER.comment("Starting and minimum player mana capacity.")
                .defineInRange("baseMana", 100, 1, 100000);
        CHUNK_BASELINE = BUILDER.comment("Chunk mana considered neutral.")
                .defineInRange("chunkBaseline", 100, 0, 10000);
        MAX_CHUNK_MANA = BUILDER.comment("Maximum value generated for a chunk.")
                .defineInRange("maxChunkMana", 200, 1, 10000);
        BASE_REGEN = BUILDER.comment("Mana restored per second in a neutral chunk.")
                .defineInRange("baseRegenPerSecond", 10, 0, 10000);
        RICH_REGEN_PER_100 = BUILDER.comment("Extra mana per second for each 100 chunk mana above baseline.")
                .defineInRange("richRegenPer100", 20, 0, 10000);
        POOR_REGEN_LOSS_PER_100 = BUILDER.comment("Mana lost from the base rate for each 100 chunk mana below baseline.")
                .defineInRange("poorRegenLossPer100", 5, 0, 10000);
        POOR_MIN_REGEN = BUILDER.comment("Minimum natural mana regeneration, even in a barren chunk.")
                .defineInRange("poorMinimumRegen", 5, 0, 10000);
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    private ManaConfig() {
    }

    public static void register() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SPEC, "archessential-server.toml");
    }
}
