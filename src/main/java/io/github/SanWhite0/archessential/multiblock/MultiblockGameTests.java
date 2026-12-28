package io.github.SanWhite0.archessential.multiblock;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestContent;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestControllerBlock;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestControllerEntity;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestTierControllerBlock;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestTierControllerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(ArchessentialCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MultiblockGameTests {
    private static final BlockPos ANCHOR = new BlockPos(2, 2, 2);
    private static final BlockPos NORTH_MARKER = new BlockPos(2, 3, 1);
    private static final BlockPos EAST_MARKER = new BlockPos(3, 3, 2);
    private static final BlockPos OPTIONAL_CORE = new BlockPos(2, 3, 2);

    private MultiblockGameTests() {}

    @GameTest(template = "alchemy_test")
    public static void multiblockPatternRejectsMalformedDefinitions(GameTestHelper h) {
        expectIllegal(() -> MultiblockPattern.builder().build(), "empty pattern");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('C', Blocks.IRON_BLOCK).where('F', Blocks.IRON_BLOCK)
                .layer("CF").layer("F").build(), "ragged layers");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('C', Blocks.IRON_BLOCK).layer("CC").build(), "duplicate anchors");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('F', Blocks.IRON_BLOCK).layer("FF").build(), "missing anchor");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('C', Blocks.IRON_BLOCK).layer("CF").build(), "unmapped token");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('C', Blocks.IRON_BLOCK)
                .optional("cap", 'T', Blocks.DIAMOND_BLOCK)
                .layer("C").build(), "optional module declared but unused");
        expectIllegal(() -> MultiblockPattern.builder()
                .optional("cap", 'C', Blocks.DIAMOND_BLOCK)
                .layer("C").build(), "anchor used as an optional module");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('F', Blocks.IRON_BLOCK)
                .optional("cap", 'F', Blocks.DIAMOND_BLOCK), "optional token reuses a required token");
        expectIllegal(() -> MultiblockPattern.builder()
                .where('C', Blocks.IRON_BLOCK)
                .optional(" ", 'T', Blocks.DIAMOND_BLOCK), "blank optional module id");

        String[] withAnchor = {"CFFFFF", "FFFFFF", "FFFFFF", "FFFFFF", "FFFFFF", "FFFFFF"};
        String[] plain = {"FFFFFF", "FFFFFF", "FFFFFF", "FFFFFF", "FFFFFF", "FFFFFF"};
        expectIllegal(() -> {
            MultiblockPattern.Builder builder = MultiblockPattern.builder()
                    .where('C', Blocks.IRON_BLOCK).where('F', Blocks.IRON_BLOCK).layer(withAnchor);
            for (int y = 1; y < 6; y++) builder.layer(plain);
            builder.build();
        }, "oversized pattern");

        MultiblockPattern valid = MultiblockPattern.builder()
                .where('C', Blocks.IRON_BLOCK).where('F', Blocks.GOLD_BLOCK).layer("FC").build();
        h.assertTrue(valid.width() == 2 && valid.height() == 1 && valid.depth() == 1
                        && valid.anchorX() == 1 && valid.anchorY() == 0 && valid.anchorZ() == 0
                        && valid.cells().size() == 2,
                "Valid pattern keeps its dimensions and anchor");

        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockPattern cube = MultiblockRegistry.require(MultiblockTestContent.DEFINITION_ID).pattern();
        MultiblockPattern.Cell marker = cube.cells().stream().filter(cell -> cell.token() == 'G').findFirst().orElseThrow();
        BlockPos anchor = new BlockPos(10, 20, 30);
        h.assertTrue(cube.worldPosition(anchor, marker, MultiblockRotation.fromFacing(Direction.NORTH)).equals(new BlockPos(10, 21, 29)),
                "NORTH keeps the front marker north of the anchor");
        h.assertTrue(cube.worldPosition(anchor, marker, MultiblockRotation.fromFacing(Direction.EAST)).equals(new BlockPos(11, 21, 30)),
                "EAST rotates the marker clockwise");
        h.assertTrue(cube.worldPosition(anchor, marker, MultiblockRotation.fromFacing(Direction.SOUTH)).equals(new BlockPos(10, 21, 31)),
                "SOUTH rotates the marker 180 degrees");
        h.assertTrue(cube.worldPosition(anchor, marker, MultiblockRotation.fromFacing(Direction.WEST)).equals(new BlockPos(9, 21, 30)),
                "WEST rotates the marker counter-clockwise");

        MultiblockMatcher customMatcher = (level, at, rotation, def) ->
                MultiblockMatch.formed(def, at, rotation, java.util.List.of(at));
        var customDefinition = new MultiblockDefinition(
                ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_custom_strategy"),
                valid, customMatcher);
        h.assertTrue(customDefinition.match(h.getLevel(), h.absolutePos(ANCHOR), Direction.NORTH).isFormed(),
                "A definition delegates to its pluggable matcher strategy");
        h.succeed();
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 80)
    public static void multiblockFormsAndRevalidatesOnChanges(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockDefinition definition = MultiblockRegistry.require(MultiblockTestContent.DEFINITION_ID);
        placePattern(h, definition.pattern(), ANCHOR, Direction.NORTH);
        h.assertTrue(h.getBlockEntity(ANCHOR) != null,
                "Test controller block entity exists immediately; block=" + h.getLevel().getBlockState(h.absolutePos(ANCHOR))
                        + ", entity=" + h.getLevel().getBlockEntity(h.absolutePos(ANCHOR)));

        h.runAfterDelay(2, () -> {
            MultiblockTestControllerEntity entity = controller(h);
            h.assertTrue(entity != null && entity.structureState() == MultiblockControllerBlockEntity.StructureState.FORMED,
                    "A matching fixed pattern forms on the next server tick; " + debug(entity));
            h.assertTrue(entity.isFormed() && entity.structureMismatches().isEmpty(),
                    "Formed state has no mismatches");
            h.assertTrue(entity.lastValidation() != null
                            && entity.lastValidation().parts().contains(h.absolutePos(NORTH_MARKER)),
                    "Validation result reports the matched part positions");
            var oldCapability = entity.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
            h.assertTrue(oldCapability.isPresent(), "A formed controller exposes its item capability");
            var handler = oldCapability.orElseThrow(IllegalStateException::new);
            h.assertTrue(handler.insertItem(0, new ItemStack(Items.IRON_INGOT), false).isEmpty(),
                    "The formed capability accepts an item");

            long validationsBeforeBreak = entity.structureValidationCount();
            h.setBlock(NORTH_MARKER, Blocks.AIR.defaultBlockState());
            h.setBlock(EAST_MARKER, Blocks.AIR.defaultBlockState());
            h.runAfterDelay(2, () -> {
                MultiblockTestControllerEntity broken = controller(h);
                h.assertTrue(broken != null && broken.structureState() == MultiblockControllerBlockEntity.StructureState.UNFORMED,
                        "Breaking a required frame block invalidates the structure");
                h.assertTrue(!oldCapability.isPresent(),
                        "The old LazyOptional is invalidated when the structure breaks");
                h.assertTrue(broken.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent() == false,
                        "An unformed controller hides its capability");
                h.assertTrue(broken.structureMismatches().stream()
                                .anyMatch(mismatch -> mismatch.worldPos().equals(h.absolutePos(NORTH_MARKER))),
                        "The mismatch reports the broken block position");
                h.assertTrue(broken.structureMismatches().stream()
                                .anyMatch(mismatch -> mismatch.worldPos().equals(h.absolutePos(EAST_MARKER))),
                        "All broken positions are reported in the same validation");
                h.assertTrue(broken.structureValidationCount() == validationsBeforeBreak + 1,
                        "Two block mutations in one tick coalesce into one full validation");

                h.setBlock(NORTH_MARKER, Blocks.GOLD_BLOCK.defaultBlockState());
                h.setBlock(EAST_MARKER, Blocks.IRON_BLOCK.defaultBlockState());
                h.runAfterDelay(2, () -> {
                    MultiblockTestControllerEntity restored = controller(h);
                    h.assertTrue(restored != null && restored.isFormed(), "Restoring the block re-forms the structure");
                    h.assertTrue(restored.getCapability(ForgeCapabilities.ITEM_HANDLER, null).isPresent(),
                            "A fresh capability is exposed after re-forming");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 80)
    public static void multiblockRotationFollowsControllerFacing(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockDefinition definition = MultiblockRegistry.require(MultiblockTestContent.DEFINITION_ID);
        placePattern(h, definition.pattern(), ANCHOR, Direction.NORTH);

        h.runAfterDelay(2, () -> {
            MultiblockTestControllerEntity north = controller(h);
            h.assertTrue(north != null && north.isFormed(), "North-facing structure forms first; " + debug(north));
            h.assertTrue(north.lastValidation() != null
                            && north.lastValidation().parts().contains(h.absolutePos(NORTH_MARKER)),
                    "North-facing marker is expected on the north face");

            BlockPos anchor = h.absolutePos(ANCHOR);
            BlockState eastState = h.getLevel().getBlockState(anchor)
                    .setValue(MultiblockTestControllerBlock.FACING, Direction.EAST);
            h.getLevel().setBlock(anchor, eastState, 3);
            h.runAfterDelay(2, () -> {
                MultiblockTestControllerEntity turned = controller(h);
                h.assertTrue(turned != null && turned.structureState() == MultiblockControllerBlockEntity.StructureState.UNFORMED,
                        "Changing controller facing marks and revalidates the structure");
                h.assertTrue(turned.structureMismatches().stream()
                                .anyMatch(mismatch -> mismatch.worldPos().equals(h.absolutePos(EAST_MARKER))),
                        "Rotated validation expects the gold marker on the east face");

                h.setBlock(NORTH_MARKER, Blocks.IRON_BLOCK.defaultBlockState());
                h.setBlock(EAST_MARKER, Blocks.GOLD_BLOCK.defaultBlockState());
                h.runAfterDelay(2, () -> {
                    MultiblockTestControllerEntity east = controller(h);
                    h.assertTrue(east != null && east.isFormed(), "East-facing rotated pattern forms");
                    h.assertTrue(east.lastValidation() != null
                                    && east.lastValidation().parts().contains(h.absolutePos(EAST_MARKER)),
                            "East-facing marker is expected on the east face");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 100)
    public static void multiblockFamilyUpgradesTierWithoutReforming(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockFamily family = MultiblockRegistry.requireFamily(MultiblockTestContent.TIER_FAMILY_ID);
        MultiblockDefinition tier1 = tier(family, 1);
        MultiblockDefinition tier2 = tier(family, 2);
        placePattern(h, tier1.pattern(), ANCHOR, Direction.NORTH,
                MultiblockTestContent.TIER_CONTROLLER.get(), Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK, true);

        h.runAfterDelay(2, () -> {
            var first = tierController(h);
            h.assertTrue(first != null && first.isFormed(), "Tier-1 structure forms with its family controller");
            h.assertTrue(first.lastMatch() != null && first.lastMatch().tier() == 1 && first.currentTier() == 1,
                    "Tier-1 is the highest matching candidate initially");
            h.assertTrue(first.tierChanges() == 0, "Initial formation does not fire onTierChanged");

            replaceStructure(h, tier2.pattern(), MultiblockTestContent.TIER_CONTROLLER.get(),
                    Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK);
            h.runAfterDelay(2, () -> {
                var upgraded = tierController(h);
                h.assertTrue(upgraded == first, "Tier upgrade keeps the same controller block entity");
                h.assertTrue(upgraded != null && upgraded.isFormed() && upgraded.currentTier() == 2
                                && upgraded.lastMatch() != null && upgraded.lastMatch().tier() == 2,
                        "Replacing the structure blocks selects the higher tier while staying FORMED");
                h.assertTrue(upgraded.tierChanges() == 1, "Tier upgrade fires onTierChanged exactly once");

                replaceStructure(h, tier1.pattern(), MultiblockTestContent.TIER_CONTROLLER.get(),
                        Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK);
                h.runAfterDelay(2, () -> {
                    var downgraded = tierController(h);
                    h.assertTrue(downgraded == first, "Tier downgrade also keeps the controller instance");
                    h.assertTrue(downgraded != null && downgraded.isFormed() && downgraded.currentTier() == 1,
                            "Removing the higher tier falls back to the matching lower tier");
                    h.assertTrue(downgraded.tierChanges() == 2, "Tier downgrade fires onTierChanged once more");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 100)
    public static void multiblockOptionalModuleAppearsWithoutReforming(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockDefinition definition = MultiblockRegistry.require(MultiblockTestContent.DEFINITION_ID);
        placePattern(h, definition.pattern(), ANCHOR, Direction.NORTH);

        h.runAfterDelay(2, () -> {
            var withoutCore = controller(h);
            h.assertTrue(withoutCore != null && withoutCore.isFormed(), "The cube forms without its optional core");
            h.assertTrue(withoutCore.lastMatch() != null && withoutCore.lastMatch().matchedModules().isEmpty(),
                    "An absent optional module is not reported as matched");
            h.assertTrue(withoutCore.lastMatch() != null
                            && !withoutCore.lastMatch().parts().contains(h.absolutePos(OPTIONAL_CORE)),
                    "Absent optional cells are not part of the formed structure");
            h.assertTrue(withoutCore.moduleChanges() == 0, "Initial formation does not fire onMatchedModulesChanged");

            h.setBlock(OPTIONAL_CORE, Blocks.DIAMOND_BLOCK.defaultBlockState());
            h.runAfterDelay(2, () -> {
                var withCore = controller(h);
                h.assertTrue(withCore == withoutCore, "Adding an optional module keeps the controller instance");
                h.assertTrue(withCore != null && withCore.isFormed(), "Adding the optional core keeps the structure formed");
                var modules = withCore.lastMatch() == null ? List.<MultiblockMatch.MatchedModule>of()
                        : withCore.lastMatch().matchedModules();
                h.assertTrue(modules.size() == 1 && modules.get(0).id().equals("core")
                                && modules.get(0).positions().equals(List.of(h.absolutePos(OPTIONAL_CORE))),
                        "The matched module reports its id and world positions");
                h.assertTrue(withCore.lastMatch().parts().contains(h.absolutePos(OPTIONAL_CORE)),
                        "Present optional cells are added to the structure parts");
                h.assertTrue(withCore.moduleChanges() == 1, "Adding a module fires onMatchedModulesChanged once");
                int partsWithCore = withCore.lastMatch().parts().size();

                h.setBlock(OPTIONAL_CORE, Blocks.AIR.defaultBlockState());
                h.runAfterDelay(2, () -> {
                    var removed = controller(h);
                    h.assertTrue(removed == withCore && removed.isFormed(),
                            "Removing the optional core returns to the module-less formed state");
                    h.assertTrue(removed.lastMatch().matchedModules().isEmpty()
                                    && removed.lastMatch().parts().size() == partsWithCore - 1,
                            "Removing the module drops it from matched modules and parts");
                    h.assertTrue(removed.moduleChanges() == 2, "Removing a module fires onMatchedModulesChanged once");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 80)
    public static void multiblockOptionalModulesRequireAllCells(GameTestHelper h) {
        var pattern = MultiblockPattern.builder()
                .where('C', Blocks.GOLD_BLOCK)
                .where('F', Blocks.IRON_BLOCK)
                .optional("cap", 'T', Blocks.DIAMOND_BLOCK)
                .layer("CFT")
                .layer("FFT")
                .build();
        var definition = new MultiblockDefinition(
                ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_optional_cap"), pattern);
        BlockPos anchor = h.absolutePos(ANCHOR);
        BlockPos capA = h.absolutePos(new BlockPos(4, 2, 2));
        BlockPos capB = h.absolutePos(new BlockPos(4, 3, 2));
        h.setBlock(new BlockPos(4, 2, 2), Blocks.AIR.defaultBlockState());
        h.setBlock(new BlockPos(4, 3, 2), Blocks.AIR.defaultBlockState());
        h.setBlock(new BlockPos(2, 2, 2), Blocks.GOLD_BLOCK.defaultBlockState());
        h.setBlock(new BlockPos(3, 2, 2), Blocks.IRON_BLOCK.defaultBlockState());
        h.setBlock(new BlockPos(2, 3, 2), Blocks.IRON_BLOCK.defaultBlockState());
        h.setBlock(new BlockPos(3, 3, 2), Blocks.IRON_BLOCK.defaultBlockState());

        var absent = definition.match(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(absent.isFormed(), "A structure with all optional cells absent still forms");
        h.assertTrue(absent.matchedModules().isEmpty(),
                "Absent optional cells do not produce matched modules");
        h.assertTrue(absent.parts().size() == 4 && !absent.parts().contains(capA) && !absent.parts().contains(capB),
                "Absent optional cells are excluded from parts");

        h.setBlock(new BlockPos(4, 2, 2), Blocks.DIAMOND_BLOCK.defaultBlockState());
        var partial = definition.match(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(partial.isInvalid(), "A partially built optional module invalidates the structure");
        h.assertTrue(partial.mismatches().size() == 1 && partial.mismatches().get(0).worldPos().equals(capB),
                "The missing optional cell is reported at its world position");
        h.assertTrue(partial.matchedModules().isEmpty(),
                "A partial optional module is not reported as matched");

        h.setBlock(new BlockPos(4, 3, 2), Blocks.DIAMOND_BLOCK.defaultBlockState());
        var present = definition.match(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(present.isFormed(), "All optional cells present form the structure");
        h.assertTrue(present.matchedModules().size() == 1 && present.matchedModules().get(0).id().equals("cap")
                        && present.matchedModules().get(0).positions().size() == 2
                        && present.matchedModules().get(0).positions().containsAll(List.of(capA, capB)),
                "The present module reports its id and both world positions");
        h.assertTrue(present.parts().size() == 6 && present.parts().containsAll(List.of(capA, capB)),
                "Present optional cells are included in parts");

        h.setBlock(new BlockPos(4, 2, 2), Blocks.STONE.defaultBlockState());
        var wrong = definition.match(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(wrong.isInvalid() && wrong.mismatches().stream()
                        .anyMatch(mismatch -> mismatch.worldPos().equals(capA)),
                "A wrong block in an optional cell is a mismatch at that position");
        h.succeed();
    }

    private static MultiblockTestControllerEntity controller(GameTestHelper h) {
        return h.getBlockEntity(ANCHOR) instanceof MultiblockTestControllerEntity entity ? entity : null;
    }

    private static MultiblockTestTierControllerEntity tierController(GameTestHelper h) {
        return h.getBlockEntity(ANCHOR) instanceof MultiblockTestTierControllerEntity entity ? entity : null;
    }

    private static MultiblockDefinition tier(MultiblockFamily family, int tier) {
        return family.tiers().stream().filter(candidate -> candidate.tier() == tier).findFirst().orElseThrow().definition();
    }

    private static String debug(MultiblockTestControllerEntity entity) {
        if (entity == null) return "controller=null";
        var validation = entity.lastValidation();
        return "state=" + entity.structureState() + ", validations=" + entity.structureValidationCount()
                + ", validation=" + (validation == null ? "null" : validation.status())
                + ", mismatches=" + entity.structureMismatches().stream().limit(3)
                .map(MultiblockValidation::describeMismatch).toList();
    }

    private static void placePattern(GameTestHelper h, MultiblockPattern pattern, BlockPos anchor, Direction facing) {
        placePattern(h, pattern, anchor, facing, MultiblockTestContent.CONTROLLER.get(),
                Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK, true);
    }

    private static void replaceStructure(GameTestHelper h, MultiblockPattern pattern, Block controllerBlock,
                                         Block frame, Block marker) {
        placePattern(h, pattern, ANCHOR, Direction.NORTH, controllerBlock, frame, marker, false);
    }

    private static void placePattern(GameTestHelper h, MultiblockPattern pattern, BlockPos anchor, Direction facing,
                                     Block controllerBlock, Block frame, Block marker, boolean includeController) {
        MultiblockRotation rotation = MultiblockRotation.fromFacing(facing);
        for (MultiblockPattern.Cell cell : pattern.cells()) {
            if (!includeController && cell.token() == 'C') continue;
            if (cell.optionalModule() != null) continue; // optional modules start absent in test structures
            int dx = cell.x() - pattern.anchorX();
            int dz = cell.z() - pattern.anchorZ();
            BlockPos relative = anchor.offset(
                    rotation.rotateX(dx, dz),
                    cell.y() - pattern.anchorY(),
                    rotation.rotateZ(dx, dz));
            h.setBlock(relative, stateFor(cell.token(), facing, controllerBlock, frame, marker));
        }
        h.assertTrue(h.getBlockEntity(anchor) != null, "Controller exists at the relative anchor after structure placement");
    }

    private static BlockState stateFor(char token, Direction facing) {
        return stateFor(token, facing, MultiblockTestContent.CONTROLLER.get(), Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK);
    }

    private static BlockState stateFor(char token, Direction facing, Block controllerBlock, Block frame, Block marker) {
        return switch (token) {
            case 'F' -> frame.defaultBlockState();
            case 'G' -> marker.defaultBlockState();
            case 'T' -> Blocks.DIAMOND_BLOCK.defaultBlockState();
            case 'A' -> Blocks.AIR.defaultBlockState();
            case 'C' -> controllerBlock.defaultBlockState()
                    .setValue(MultiblockTestTierControllerBlock.FACING, facing);
            default -> throw new IllegalArgumentException("Unexpected test token: " + token);
        };
    }

    private static void expectIllegal(Runnable action, String label) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected pattern builder to reject: " + label);
    }
}
