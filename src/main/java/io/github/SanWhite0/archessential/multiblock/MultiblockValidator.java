package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Pure, read-only pattern validator: world snapshot + anchor/orientation -> result. */
public final class MultiblockValidator {
    private MultiblockValidator() {}

    public static MultiblockValidation validate(LevelReader level, BlockPos anchor, Direction facing,
                                                MultiblockDefinition definition) {
        return validate(level, anchor, MultiblockRotation.fromFacing(facing), definition);
    }

    public static MultiblockValidation validate(LevelReader level, BlockPos anchor, MultiblockRotation rotation,
                                                MultiblockDefinition definition) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(rotation, "rotation");
        Objects.requireNonNull(definition, "definition");
        MultiblockPattern pattern = definition.pattern();
        MultiblockBounds bounds = pattern.worldBounds(anchor, rotation);
        if (!bounds.isLoaded(level)) return MultiblockValidation.notLoaded(definition, anchor, rotation);

        List<BlockPos> parts = new ArrayList<>(pattern.cells().size());
        List<MultiblockValidation.Mismatch> mismatches = new ArrayList<>();
        for (MultiblockPattern.Cell cell : pattern.cells()) {
            BlockPos worldPos = pattern.worldPosition(anchor, cell, rotation);
            BlockState state = level.getBlockState(worldPos);
            parts.add(worldPos);
            if (!cell.predicate().matches(state))
                mismatches.add(new MultiblockValidation.Mismatch(worldPos, cell.token(), cell.predicate(), state));
        }
        return mismatches.isEmpty()
                ? MultiblockValidation.formed(definition, anchor, rotation, parts)
                : MultiblockValidation.invalid(definition, anchor, rotation, parts, mismatches);
    }
}
