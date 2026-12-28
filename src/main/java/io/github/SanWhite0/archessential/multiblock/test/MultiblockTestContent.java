package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.multiblock.MultiblockDefinition;
import io.github.SanWhite0.archessential.multiblock.MultiblockFamily;
import io.github.SanWhite0.archessential.multiblock.MultiblockPattern;
import io.github.SanWhite0.archessential.multiblock.MultiblockRegistry;
import io.github.SanWhite0.archessential.multiblock.TierDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/**
 * Internal reference multiblock used by GameTests. It is not in the creative tab and has no item.
 * Real machines should copy the registration/controller pattern, not this fixture's UUID or health.
 */
public final class MultiblockTestContent {
    public static final ResourceLocation DEFINITION_ID =
            ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_hollow_cube");
    public static final ResourceLocation TIER_FAMILY_ID =
            ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_tier_family");

    public static final RegistryObject<Block> CONTROLLER = ArchessentialCraft.BLOCKS.register(
            "multiblock_test_controller",
            () -> new MultiblockTestControllerBlock(BlockBehaviour.Properties.of().strength(2.0F).noOcclusion()));
    public static final RegistryObject<BlockEntityType<MultiblockTestControllerEntity>> CONTROLLER_ENTITY =
            ArchessentialCraft.BLOCK_ENTITIES.register("multiblock_test_controller",
                    () -> BlockEntityType.Builder.of(MultiblockTestControllerEntity::new, CONTROLLER.get()).build(null));
    public static final RegistryObject<Block> TIER_CONTROLLER = ArchessentialCraft.BLOCKS.register(
            "multiblock_test_tier_controller",
            () -> new MultiblockTestTierControllerBlock(BlockBehaviour.Properties.of().strength(2.0F).noOcclusion()));
    public static final RegistryObject<BlockEntityType<MultiblockTestTierControllerEntity>> TIER_CONTROLLER_ENTITY =
            ArchessentialCraft.BLOCK_ENTITIES.register("multiblock_test_tier_controller",
                    () -> BlockEntityType.Builder.of(MultiblockTestTierControllerEntity::new, TIER_CONTROLLER.get()).build(null));

    private static boolean definitionRegistered;

    private MultiblockTestContent() {}

    /** Forces the deferred registrations above to run before {@code BLOCKS.register(bus)} in mod construction. */
    public static void register() {}

    public static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(MultiblockTestContent::ensureDefinitionRegistered);
    }

    public static synchronized void ensureDefinitionRegistered() {
        if (definitionRegistered) return;
        MultiblockPattern pattern = hollowCubeWithOptionalCore(CONTROLLER.get());
        MultiblockRegistry.register(new MultiblockDefinition(DEFINITION_ID, pattern));

        // Reference tier family: the controller stays in place; frame and marker blocks define the tier.
        MultiblockFamily family = new MultiblockFamily(TIER_FAMILY_ID, List.of(
                new TierDefinition(1, new MultiblockDefinition(
                        ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_tier_1"),
                        hollowCube(TIER_CONTROLLER.get(), Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK))),
                new TierDefinition(2, new MultiblockDefinition(
                        ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_tier_2"),
                        hollowCube(TIER_CONTROLLER.get(), Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK)))));
        MultiblockRegistry.register(family);
        definitionRegistered = true;
    }

    /** The reference cube plus a fixed-position diamond "core" that may be absent (air). */
    private static MultiblockPattern hollowCubeWithOptionalCore(Block controller) {
        return MultiblockPattern.builder()
                .where('F', Blocks.IRON_BLOCK)
                .where('G', Blocks.GOLD_BLOCK)
                .where('A', Blocks.AIR)
                .where('C', controller)
                .optional("core", 'T', Blocks.DIAMOND_BLOCK)
                .layer("FFF", "FCF", "FFF")
                .layer("FGF", "FTF", "FFF")
                .layer("FFF", "FAF", "FFF")
                .build();
    }

    private static MultiblockPattern hollowCube(Block controller, Block frame, Block marker) {
        return MultiblockPattern.builder()
                .where('F', frame)
                .where('G', marker)
                .where('A', Blocks.AIR)
                .where('C', controller)
                // Bottom floor with the controller at its centre.
                .layer("FFF", "FCF", "FFF")
                // Gold marker on the north face; hollow interior.
                .layer("FGF", "FAF", "FFF")
                .layer("FFF", "FAF", "FFF")
                .build();
    }
}
