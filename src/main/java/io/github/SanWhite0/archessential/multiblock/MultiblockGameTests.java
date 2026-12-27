package io.github.SanWhite0.archessential.multiblock;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestContent;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestControllerBlock;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestControllerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ArchessentialCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MultiblockGameTests {
    private static final BlockPos ANCHOR = new BlockPos(2, 2, 2);
    private static final BlockPos NORTH_MARKER = new BlockPos(2, 3, 1);
    private static final BlockPos EAST_MARKER = new BlockPos(3, 3, 2);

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

    private static MultiblockTestControllerEntity controller(GameTestHelper h) {
        return h.getBlockEntity(ANCHOR) instanceof MultiblockTestControllerEntity entity ? entity : null;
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
        MultiblockRotation rotation = MultiblockRotation.fromFacing(facing);
        for (MultiblockPattern.Cell cell : pattern.cells()) {
            int dx = cell.x() - pattern.anchorX();
            int dz = cell.z() - pattern.anchorZ();
            BlockPos relative = anchor.offset(
                    rotation.rotateX(dx, dz),
                    cell.y() - pattern.anchorY(),
                    rotation.rotateZ(dx, dz));
            h.setBlock(relative, stateFor(cell.token(), facing));
        }
        h.assertTrue(h.getBlockEntity(anchor) != null, "Controller exists at the relative anchor after pattern placement");
    }

    private static BlockState stateFor(char token, Direction facing) {
        return switch (token) {
            case 'F' -> Blocks.IRON_BLOCK.defaultBlockState();
            case 'G' -> Blocks.GOLD_BLOCK.defaultBlockState();
            case 'A' -> Blocks.AIR.defaultBlockState();
            case 'C' -> MultiblockTestContent.CONTROLLER.get().defaultBlockState()
                    .setValue(MultiblockTestControllerBlock.FACING, facing);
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
