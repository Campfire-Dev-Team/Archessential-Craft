package io.github.SanWhite0.archessential.multiblock;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestContent;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestControllerBlock;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestControllerEntity;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestLineControllerEntity;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestTierControllerBlock;
import io.github.SanWhite0.archessential.multiblock.test.MultiblockTestTierControllerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.ItemStackHandler;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
                h.assertTrue(broken.structureMismatches().stream()
                                .allMatch(mismatch -> mismatch.kind() == MultiblockValidation.Mismatch.Kind.MISSING_BLOCK),
                        "Blocks replaced by air are classified as MISSING_BLOCK");
                h.assertTrue(MultiblockCommands.describe(broken).contains("state=UNFORMED")
                                && MultiblockCommands.describe(broken).contains("MISSING_BLOCK"),
                        "The diagnostic summary reports state and classified mismatches");
                h.assertTrue(broken.structureValidationCount() == validationsBeforeBreak + 1,
                        "Two block mutations in one tick coalesce into one full validation");

                h.setBlock(NORTH_MARKER, Blocks.GOLD_BLOCK.defaultBlockState());
                h.setBlock(EAST_MARKER, Blocks.IRON_BLOCK.defaultBlockState());
                h.runAfterDelay(2, () -> {
                    MultiblockTestControllerEntity restored = controller(h);
                    h.assertTrue(restored != null && restored.isFormed(), "Restoring the block re-forms the structure");
                    h.assertTrue(restored.getCapability(ForgeCapabilities.ITEM_HANDLER, null).isPresent(),
                            "A fresh capability is exposed after re-forming");
                    long validationsBeforeNotify = restored.structureValidationCount();
                    h.getLevel().updateNeighborsAt(h.absolutePos(NORTH_MARKER), Blocks.GOLD_BLOCK);
                    h.runAfterDelay(2, () -> {
                        MultiblockTestControllerEntity unchanged = controller(h);
                        h.assertTrue(unchanged == restored && unchanged.isFormed()
                                        && unchanged.structureValidationCount() == validationsBeforeNotify,
                                "A neighbor notification at a position that still matches does not trigger a full validation");
                        h.succeed();
                    });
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
                h.assertTrue(turned.structureMismatches().stream()
                                .filter(mismatch -> mismatch.worldPos().equals(h.absolutePos(EAST_MARKER)))
                                .allMatch(mismatch -> mismatch.kind() == MultiblockValidation.Mismatch.Kind.WRONG_BLOCK),
                        "A present but wrong block is classified as WRONG_BLOCK");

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
            var tierCapability = first.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
            h.assertTrue(tierCapability.isPresent() && tierCapability.orElseThrow(IllegalStateException::new)
                            .insertItem(0, new ItemStack(Items.IRON_INGOT, 2), false).isEmpty(),
                    "The formed tier controller exposes its gated inventory");

            replaceStructure(h, tier2.pattern(), MultiblockTestContent.TIER_CONTROLLER.get(),
                    Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK);
            h.runAfterDelay(2, () -> {
                var upgraded = tierController(h);
                h.assertTrue(upgraded == first, "Tier upgrade keeps the same controller block entity");
                h.assertTrue(upgraded != null && upgraded.isFormed() && upgraded.currentTier() == 2
                                && upgraded.lastMatch() != null && upgraded.lastMatch().tier() == 2,
                        "Replacing the structure blocks selects the higher tier while staying FORMED");
                h.assertTrue(upgraded.tierChanges() == 1, "Tier upgrade fires onTierChanged exactly once");
                h.assertTrue(upgraded.getUpdateTag().getInt("SyncTier") == 2
                                && upgraded.getUpdateTag().getString("SyncState").equals("FORMED"),
                        "The update tag carries the upgraded formed tier");
                h.assertTrue(tierCapability.isPresent() && upgraded.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                                .orElseThrow(IllegalStateException::new).getStackInSlot(0).getCount() == 2,
                        "Tier upgrade keeps the capability reference and inventory contents without duplication");

                replaceStructure(h, tier1.pattern(), MultiblockTestContent.TIER_CONTROLLER.get(),
                        Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK);
                h.runAfterDelay(2, () -> {
                    var downgraded = tierController(h);
                    h.assertTrue(downgraded == first, "Tier downgrade also keeps the controller instance");
                    h.assertTrue(downgraded != null && downgraded.isFormed() && downgraded.currentTier() == 1,
                            "Removing the higher tier falls back to the matching lower tier");
                    h.assertTrue(downgraded.tierChanges() == 2, "Tier downgrade fires onTierChanged once more");
                    h.assertTrue(downgraded.getUpdateTag().getInt("SyncTier") == 1,
                            "The update tag follows the downgraded tier");
                    h.assertTrue(tierCapability.isPresent() && downgraded.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                                    .orElseThrow(IllegalStateException::new).getStackInSlot(0).getCount() == 2,
                            "Tier downgrade keeps the inventory and capability alive");
                    h.setBlock(NORTH_MARKER, Blocks.AIR.defaultBlockState());
                    h.runAfterDelay(2, () -> {
                        var broken = tierController(h);
                        h.assertTrue(broken == first && !broken.isFormed(),
                                "Removing a tier-1 frame block unforms the controller");
                        h.assertTrue(!broken.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent()
                                        && !tierCapability.isPresent(),
                                "An unformed transition hides and invalidates the gated capability");
                        h.assertTrue(broken.getUpdateTag().getString("SyncState").equals("UNFORMED"),
                                "Breaking the structure clears the synced formed state");
                        h.setBlock(NORTH_MARKER, Blocks.GOLD_BLOCK.defaultBlockState());
                        h.runAfterDelay(2, () -> {
                            var restored = tierController(h);
                            h.assertTrue(restored == first && restored.isFormed() && restored.currentTier() == 1,
                                    "Restoring the tier-1 marker re-forms tier 1");
                            h.assertTrue(restored.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                                            .orElseThrow(IllegalStateException::new).getStackInSlot(0).getCount() == 2,
                                    "Unforming and re-forming keeps the inventory without dropping or duplicating it");
                            h.succeed();
                        });
                    });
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
        h.assertTrue(partial.mismatches().get(0).kind() == MultiblockValidation.Mismatch.Kind.MODULE_INCOMPLETE,
                "A partially built optional module is classified as MODULE_INCOMPLETE");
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
        h.assertTrue(wrong.mismatches().stream()
                        .allMatch(mismatch -> mismatch.kind() == MultiblockValidation.Mismatch.Kind.MODULE_INCOMPLETE),
                "Every mismatch inside an incomplete optional module carries the module error kind");
        h.succeed();
    }

    @GameTest(template = "alchemy_test")
    public static void multiblockCapabilityGateHandlesSidesAndInvalidation(GameTestHelper h) {
        boolean[] open = {true};
        MultiblockCapabilityGate gate = new MultiblockCapabilityGate(() -> open[0]);
        ItemStackHandler items = new ItemStackHandler(1);
        FluidTank tank = new FluidTank(1000);
        gate.register(ForgeCapabilities.ITEM_HANDLER, () -> items);
        gate.register(ForgeCapabilities.FLUID_HANDLER, Direction.UP, () -> tank);
        var itemUp = gate.get(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
        var itemNull = gate.get(ForgeCapabilities.ITEM_HANDLER, null);
        var fluidUp = gate.get(ForgeCapabilities.FLUID_HANDLER, Direction.UP);
        h.assertTrue(itemUp.isPresent() && itemUp.orElseThrow(IllegalStateException::new) == items
                        && itemNull.isPresent() && itemNull.orElseThrow(IllegalStateException::new) == items,
                "A side-less registration is a wildcard, including null-side queries");
        h.assertTrue(fluidUp.isPresent() && fluidUp.orElseThrow(IllegalStateException::new) == tank,
                "A sided registration serves its exact side");
        h.assertTrue(!gate.get(ForgeCapabilities.FLUID_HANDLER, Direction.DOWN).isPresent()
                        && !gate.get(ForgeCapabilities.FLUID_HANDLER, null).isPresent(),
                "A sided registration does not leak to other sides");
        open[0] = false;
        gate.invalidate();
        h.assertTrue(!itemUp.isPresent() && !itemNull.isPresent() && !fluidUp.isPresent(),
                "Closing and invalidating drops every previously handed out view");
        h.assertTrue(!gate.get(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent(),
                "A closed gate resolves nothing");
        open[0] = true;
        var recreated = gate.get(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
        h.assertTrue(recreated.isPresent() && recreated != itemUp
                        && recreated.orElseThrow(IllegalStateException::new) == items,
                "Reopening creates a fresh LazyOptional backed by the provider");
        h.succeed();
    }

    @GameTest(template = "alchemy_test")
    public static void multiblockItemIoEnforcesRolesAndReservations(GameTestHelper h) {
        ItemStackHandler internal = new ItemStackHandler(3);
        boolean[] locked = {false};
        MultiblockItemIo view = new MultiblockItemIo(internal,
                List.of(MultiblockItemIo.SlotRole.INPUT, MultiblockItemIo.SlotRole.OUTPUT, MultiblockItemIo.SlotRole.BOTH),
                slot -> locked[0] && slot == 2);
        h.assertTrue(view.getSlots() == 3 && view.role(0) == MultiblockItemIo.SlotRole.INPUT,
                "The external view keeps one role per internal slot");
        h.assertTrue(view.insertItem(0, new ItemStack(Items.IRON_INGOT, 4), false).isEmpty()
                        && view.getStackInSlot(0).getCount() == 4,
                "An INPUT slot accepts external inserts");
        h.assertTrue(view.extractItem(0, 1, false).isEmpty() && internal.getStackInSlot(0).getCount() == 4,
                "An INPUT slot cannot be extracted externally");
        h.assertTrue(view.insertItem(1, new ItemStack(Items.GOLD_INGOT), false).getCount() == 1
                        && internal.getStackInSlot(1).isEmpty(),
                "An OUTPUT slot rejects external inserts");
        internal.setStackInSlot(1, new ItemStack(Items.GOLD_INGOT, 2));
        h.assertTrue(view.extractItem(1, 2, false).getCount() == 2 && internal.getStackInSlot(1).isEmpty(),
                "An OUTPUT slot can be extracted externally");
        h.assertTrue(view.insertItem(2, new ItemStack(Items.DIAMOND, 2), false).isEmpty()
                        && internal.getStackInSlot(2).getCount() == 2,
                "A BOTH slot accepts external inserts");
        locked[0] = true;
        h.assertTrue(view.insertItem(2, new ItemStack(Items.DIAMOND), false).getCount() == 1
                        && view.extractItem(2, 1, false).isEmpty()
                        && !view.isItemValid(2, new ItemStack(Items.DIAMOND)),
                "A reserved slot rejects inserts, extraction and validation");
        locked[0] = false;
        h.assertTrue(view.extractItem(2, 2, false).getCount() == 2,
                "Releasing the reservation reopens the slot");
        boolean rejected = false;
        try {
            new MultiblockItemIo(internal, List.of(MultiblockItemIo.SlotRole.INPUT));
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        h.assertTrue(rejected, "A role list that does not match the internal slot count is rejected");
        h.succeed();
    }

    @GameTest(template = "alchemy_test")
    public static void multiblockTransfersCommitOnlyWhenEverythingFits(GameTestHelper h) {
        var oneSlot = new ItemStackHandler(1);
        List<ItemStack> tooMany = List.of(new ItemStack(Items.STONE, 32), new ItemStack(Items.DIRT, 64));
        h.assertTrue(!MultiblockTransfers.canInsertItems(oneSlot, tooMany)
                        && !MultiblockTransfers.insertItems(oneSlot, tooMany) && oneSlot.getStackInSlot(0).isEmpty(),
                "An item batch that does not fit all slots is rejected before any insertion");
        var twoSlots = new ItemStackHandler(2);
        h.assertTrue(MultiblockTransfers.canInsertItems(twoSlots, tooMany)
                        && MultiblockTransfers.insertItems(twoSlots, tooMany)
                        && twoSlots.getStackInSlot(0).getCount() == 32 && twoSlots.getStackInSlot(1).getCount() == 64,
                "An item batch plans cumulatively across slots and then commits");
        var outputOnly = new MultiblockItemIo(oneSlot, List.of(MultiblockItemIo.SlotRole.OUTPUT));
        h.assertTrue(!MultiblockTransfers.insertItems(outputOnly, List.of(new ItemStack(Items.STONE)))
                        && oneSlot.getStackInSlot(0).isEmpty(),
                "A view with no insertable slot rejects the batch");

        FluidTank tank = new FluidTank(1000);
        h.assertTrue(tank.fill(new FluidStack(Fluids.WATER, 600), IFluidHandler.FluidAction.EXECUTE) == 600,
                "The test tank accepts its first fill");
        h.assertTrue(!MultiblockTransfers.canFillFluid(tank, new FluidStack(Fluids.WATER, 600))
                        && !MultiblockTransfers.fillFluid(tank, new FluidStack(Fluids.WATER, 600))
                        && tank.getFluidAmount() == 600,
                "A fluid amount larger than the remaining capacity is rejected without filling");
        h.assertTrue(MultiblockTransfers.fillFluid(tank, new FluidStack(Fluids.WATER, 400))
                        && tank.getFluidAmount() == 1000,
                "A fluid amount that fits exactly is committed");
        h.assertTrue(!MultiblockTransfers.canFillFluid(tank, new FluidStack(Fluids.WATER, 1))
                        && !MultiblockTransfers.fillFluid(tank, new FluidStack(Fluids.WATER, 1)),
                "A full tank rejects any additional fluid");
        h.succeed();
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 100)
    public static void multiblockItemPortProxiesTheControllerInventory(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockDefinition definition = MultiblockRegistry.require(MultiblockTestContent.DEFINITION_ID);
        placePattern(h, definition.pattern(), ANCHOR, Direction.NORTH);
        BlockPos portPos = new BlockPos(2, 4, 2); // local (1,2,1) under the (2,2,2) anchor

        h.runAfterDelay(2, () -> {
            var withoutPort = controller(h);
            h.assertTrue(withoutPort != null && withoutPort.isFormed(), "The cube forms without its optional item port");
            h.setBlock(portPos, MultiblockTestContent.ITEM_PORT.get().defaultBlockState());
            h.runAfterDelay(2, () -> {
                var withPort = controller(h);
                h.assertTrue(withPort != null && withPort.isFormed(), "Adding an item port keeps the structure formed");
                h.assertTrue(withPort.lastMatch() != null && withPort.lastMatch().matchedModules().stream()
                                .anyMatch(module -> module.id().equals("port")),
                        "The optional item port is reported as a matched module");
                var port = h.getBlockEntity(portPos) instanceof MultiblockPortBlockEntity entity ? entity : null;
                h.assertTrue(port != null && h.absolutePos(ANCHOR).equals(port.controllerPos()),
                        "The controller binds the port to its own position");
                var controllerCap = withPort.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
                var portCap = port.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP);
                h.assertTrue(controllerCap.isPresent() && portCap.isPresent(),
                        "The port exposes the controller's gated item capability");
                h.assertTrue(portCap.orElseThrow(IllegalStateException::new)
                                == controllerCap.orElseThrow(IllegalStateException::new),
                        "The port proxies the same handler instance and stores no inventory");
                h.assertTrue(portCap.orElseThrow(IllegalStateException::new)
                                .insertItem(0, new ItemStack(Items.IRON_INGOT, 3), false).isEmpty(),
                        "Items can be inserted through the port");
                h.assertTrue(controllerCap.orElseThrow(IllegalStateException::new).getStackInSlot(0).getCount() == 3,
                        "The controller's authoritative inventory holds the items inserted through the port");
                var syncTag = withPort.getUpdateTag();
                h.assertTrue(syncTag.getString("SyncState").equals("FORMED")
                                && syncTag.getList("SyncModules", Tag.TAG_STRING).size() == 1
                                && syncTag.getList("SyncModules", Tag.TAG_STRING).getString(0).equals("port"),
                        "The update tag carries only the formed state/tier/module summary");
                var clientCopy = new MultiblockTestControllerEntity(h.absolutePos(ANCHOR), withPort.getBlockState());
                ((MultiblockControllerBlockEntity) clientCopy).readSyncedTag(syncTag);
                h.assertTrue(clientCopy.syncedStructureState() == MultiblockControllerBlockEntity.StructureState.FORMED
                                && clientCopy.syncedModules().equals(List.of("port")) && clientCopy.syncedTier() == 0,
                        "A peer can read the client summary without running a validator");
                h.assertTrue(withPort.getUpdatePacket() != null, "The controller provides a block-entity update packet");

                h.setBlock(portPos, Blocks.AIR.defaultBlockState());
                h.assertTrue(!portCap.isPresent(),
                        "Removing the port invalidates views previously returned by it");
                h.assertTrue(withPort.isFormed(), "The cube still forms when the optional port is absent");
                h.runAfterDelay(2, () -> {
                    var afterRemoval = controller(h);
                    h.assertTrue(afterRemoval == withPort && afterRemoval.isFormed(),
                            "The controller stays the same after the port is removed");
                    h.assertTrue(afterRemoval.lastMatch().matchedModules().stream()
                                    .noneMatch(module -> module.id().equals("port")),
                            "A removed port is no longer a matched module");
                    h.assertTrue(afterRemoval.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                                    .orElseThrow(IllegalStateException::new).getStackInSlot(0).getCount() == 3,
                            "Removing a port does not drop or duplicate controller inventory");
                    h.assertTrue(afterRemoval.getUpdateTag().getList("SyncModules", Tag.TAG_STRING).isEmpty(),
                            "Removing the module removes it from the synced summary");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 100)
    public static void multiblockOwnershipRejectsOverlappingStructures(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        BlockPos firstPos = new BlockPos(1, 2, 2);
        BlockPos secondPos = new BlockPos(4, 2, 2);
        BlockPos sharedLeft = new BlockPos(2, 2, 2);
        BlockPos sharedRight = new BlockPos(3, 2, 2);
        h.setBlock(sharedLeft, Blocks.IRON_BLOCK.defaultBlockState());
        h.setBlock(sharedRight, Blocks.IRON_BLOCK.defaultBlockState());
        h.setBlock(firstPos, MultiblockTestContent.LINE_CONTROLLER.get().defaultBlockState()
                .setValue(MultiblockControllerBlock.FACING, Direction.NORTH));
        h.runAfterDelay(2, () -> {
            var first = h.getBlockEntity(firstPos) instanceof MultiblockTestLineControllerEntity entity ? entity : null;
            h.assertTrue(first != null && first.isFormed(), "The first line structure claims the shared frames and forms");
            h.assertTrue(h.absolutePos(firstPos).equals(MultiblockClaims.ownerOf(h.getLevel(), h.absolutePos(sharedLeft)))
                            && h.absolutePos(firstPos).equals(MultiblockClaims.ownerOf(h.getLevel(), h.absolutePos(sharedRight))),
                    "Claim registry maps shared positions to the first controller");
            h.setBlock(secondPos, MultiblockTestContent.LINE_CONTROLLER.get().defaultBlockState()
                    .setValue(MultiblockControllerBlock.FACING, Direction.SOUTH));
            h.runAfterDelay(2, () -> {
                var second = h.getBlockEntity(secondPos) instanceof MultiblockTestLineControllerEntity entity ? entity : null;
                h.assertTrue(second != null && second.structureState() == MultiblockControllerBlockEntity.StructureState.UNFORMED,
                        "An overlapping second structure is rejected instead of forming");
                var conflicts = second.lastMatch() == null ? List.<MultiblockMatch.ClaimConflict>of()
                        : second.lastMatch().claimConflicts();
                h.assertTrue(second.lastMatch() != null && second.lastMatch().isInvalid() && conflicts.size() == 2
                                && conflicts.stream().allMatch(conflict -> conflict.owner().equals(h.absolutePos(firstPos)))
                                && conflicts.stream().map(MultiblockMatch.ClaimConflict::position).collect(Collectors.toSet())
                                        .equals(Set.of(h.absolutePos(sharedLeft), h.absolutePos(sharedRight))),
                        "The rejected structure reports both shared positions and the owning controller");
                h.setBlock(firstPos, Blocks.AIR.defaultBlockState());
                second.markStructureDirty();
                h.runAfterDelay(2, () -> {
                    h.assertTrue(second.isFormed(), "Removing the owner releases its claims so the waiting structure forms");
                    h.assertTrue(h.absolutePos(secondPos).equals(MultiblockClaims.ownerOf(h.getLevel(), h.absolutePos(sharedLeft))),
                            "The newly formed controller owns the previously shared positions");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 80)
    public static void multiblockMismatchKindsAndTierFailure(GameTestHelper h) {
        var pattern = MultiblockPattern.builder()
                .where('C', Blocks.GOLD_BLOCK)
                .where('F', Blocks.IRON_BLOCK)
                .where('A', Blocks.AIR)
                .layer("CFA")
                .build();
        var definition = new MultiblockDefinition(
                ResourceLocation.fromNamespaceAndPath(ArchessentialCraft.MOD_ID, "test_issue_kinds"), pattern);
        BlockPos anchor = h.absolutePos(ANCHOR);
        h.setBlock(new BlockPos(2, 2, 2), Blocks.GOLD_BLOCK.defaultBlockState());
        h.setBlock(new BlockPos(4, 2, 2), Blocks.STONE.defaultBlockState());
        var missingAndExtra = definition.match(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(missingAndExtra.isInvalid() && missingAndExtra.mismatches().size() == 2,
                "Missing and extra blocks are both reported in one pass");
        h.assertTrue(missingAndExtra.mismatches().stream().anyMatch(mismatch ->
                        mismatch.worldPos().equals(h.absolutePos(new BlockPos(3, 2, 2)))
                                && mismatch.kind() == MultiblockValidation.Mismatch.Kind.MISSING_BLOCK),
                "An air block where a required frame belongs is MISSING_BLOCK");
        h.assertTrue(missingAndExtra.mismatches().stream().anyMatch(mismatch ->
                        mismatch.worldPos().equals(h.absolutePos(new BlockPos(4, 2, 2)))
                                && mismatch.kind() == MultiblockValidation.Mismatch.Kind.EXTRA_BLOCK),
                "A non-air block where air is required is EXTRA_BLOCK");
        h.setBlock(new BlockPos(3, 2, 2), Blocks.STONE.defaultBlockState());
        h.setBlock(new BlockPos(4, 2, 2), Blocks.AIR.defaultBlockState());
        var wrong = definition.match(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(wrong.isInvalid() && wrong.mismatches().size() == 1
                        && wrong.mismatches().get(0).kind() == MultiblockValidation.Mismatch.Kind.WRONG_BLOCK,
                "A present but wrong required block is WRONG_BLOCK");

        MultiblockTestContent.ensureDefinitionRegistered();
        var family = MultiblockRegistry.requireFamily(MultiblockTestContent.TIER_FAMILY_ID);
        var noTier = family.resolve(h.getLevel(), anchor, Direction.NORTH);
        h.assertTrue(noTier.isInvalid() && noTier.allTiersFailed() && noTier.tier() >= 1,
                "When every tier fails, the family result keeps the nearest candidate tier and marks allTiersFailed");
        h.succeed();
    }

    @GameTest(template = "alchemy_test")
    public static void multiblockValidationBudgetIsPerTick(GameTestHelper h) {
        long tick = Long.MAX_VALUE - 100;
        for (int i = 0; i < MultiblockControllerBlockEntity.MAX_VALIDATIONS_PER_TICK; i++) {
            h.assertTrue(MultiblockControllerTracker.tryAcquireValidation(h.getLevel(), tick),
                    "The per-tick budget grants validation " + (i + 1));
        }
        h.assertTrue(!MultiblockControllerTracker.tryAcquireValidation(h.getLevel(), tick),
                "A validation beyond the per-tick cap is deferred");
        h.assertTrue(MultiblockControllerTracker.tryAcquireValidation(h.getLevel(), tick + 1),
                "The next tick receives a fresh validation budget");
        h.succeed();
    }

    @GameTest(template = "alchemy_test", timeoutTicks = 80)
    public static void multiblockServerLoadResetsStateAndRevalidates(GameTestHelper h) {
        MultiblockTestContent.ensureDefinitionRegistered();
        MultiblockDefinition definition = MultiblockRegistry.require(MultiblockTestContent.DEFINITION_ID);
        placePattern(h, definition.pattern(), ANCHOR, Direction.NORTH);

        h.runAfterDelay(2, () -> {
            var formed = controller(h);
            h.assertTrue(formed != null && formed.isFormed(), "Structure forms before the reload simulation");
            h.assertTrue(formed.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                            .orElseThrow(IllegalStateException::new)
                            .insertItem(0, new ItemStack(Items.IRON_INGOT, 2), false).isEmpty(),
                    "The formed controller accepts an item before reload");
            var saved = formed.saveWithoutMetadata();
            formed.load(saved);
            h.assertTrue(formed.structureState() == MultiblockControllerBlockEntity.StructureState.PENDING,
                    "Server load resets the authoritative state to PENDING instead of trusting saved FORMED");
            h.assertTrue(!formed.getCapability(ForgeCapabilities.ITEM_HANDLER, null).isPresent(),
                    "Capabilities are hidden while the reloaded controller waits for validation");
            h.runAfterDelay(2, () -> {
                var revalidated = controller(h);
                h.assertTrue(revalidated == formed && revalidated.isFormed(),
                        "The reloaded controller revalidates on a later tick and forms again");
                h.assertTrue(revalidated.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                                .orElseThrow(IllegalStateException::new).getStackInSlot(0).getCount() == 2,
                        "Reloading preserves the controller inventory");
                h.succeed();
            });
        });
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
