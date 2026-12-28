package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Validates a {@link MultiblockPattern} against a read-only world snapshot. */
public final class FixedPatternMatcher implements MultiblockMatcher {
    public static final FixedPatternMatcher INSTANCE = new FixedPatternMatcher();

    private FixedPatternMatcher() {}

    @Override
    public MultiblockMatch match(LevelReader level, BlockPos anchor, MultiblockRotation rotation,
                                 MultiblockDefinition definition) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(rotation, "rotation");
        Objects.requireNonNull(definition, "definition");
        MultiblockPattern pattern = definition.pattern();
        MultiblockBounds bounds = pattern.worldBounds(anchor, rotation);
        if (!bounds.isLoaded(level)) return MultiblockMatch.notLoaded(definition, anchor, rotation);

        List<BlockPos> parts = new ArrayList<>(pattern.cells().size());
        List<MultiblockValidation.Mismatch> mismatches = new ArrayList<>();
        Map<String, List<OptionalSample>> optionalSamples = new LinkedHashMap<>();
        for (MultiblockPattern.Cell cell : pattern.cells()) {
            BlockPos worldPos = pattern.worldPosition(anchor, cell, rotation);
            BlockState state = level.getBlockState(worldPos);
            if (cell.optionalModule() == null) {
                parts.add(worldPos);
                if (!cell.predicate().matches(state))
                    mismatches.add(new MultiblockValidation.Mismatch(worldPos, cell.token(), cell.predicate(), state,
                            classify(cell.predicate(), state)));
            } else {
                optionalSamples.computeIfAbsent(cell.optionalModule(), ignored -> new ArrayList<>())
                        .add(new OptionalSample(cell, worldPos, state));
            }
        }
        List<MultiblockMatch.MatchedModule> matchedModules = new ArrayList<>();
        for (MultiblockModule module : pattern.optionalModules()) {
            List<OptionalSample> samples = optionalSamples.get(module.id());
            if (samples == null || samples.isEmpty()) continue;
            boolean allPresent = samples.stream().allMatch(sample -> module.present().matches(sample.state()));
            boolean allAbsent = samples.stream().allMatch(sample -> module.absent().matches(sample.state()));
            if (allPresent) {
                List<BlockPos> positions = samples.stream().map(OptionalSample::pos).toList();
                parts.addAll(positions);
                matchedModules.add(new MultiblockMatch.MatchedModule(module.id(), positions));
            } else if (!allAbsent) {
                for (OptionalSample sample : samples) {
                    if (!module.present().matches(sample.state()))
                        mismatches.add(new MultiblockValidation.Mismatch(sample.pos(), sample.cell().token(),
                                module.present(), sample.state(), MultiblockValidation.Mismatch.Kind.MODULE_INCOMPLETE));
                }
            }
        }
        MultiblockMatch result = mismatches.isEmpty()
                ? MultiblockMatch.formed(definition, anchor, rotation, parts)
                : MultiblockMatch.invalid(definition, anchor, rotation, parts, mismatches);
        return result.annotate(0, matchedModules);
    }

    private record OptionalSample(MultiblockPattern.Cell cell, BlockPos pos, BlockState state) {}

    private static MultiblockValidation.Mismatch.Kind classify(BlockPredicate expected, BlockState actual) {
        if (actual.isAir()) return MultiblockValidation.Mismatch.Kind.MISSING_BLOCK;
        if (expected.matches(Blocks.AIR.defaultBlockState()))
            return MultiblockValidation.Mismatch.Kind.EXTRA_BLOCK;
        return MultiblockValidation.Mismatch.Kind.WRONG_BLOCK;
    }
}
