package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;

/** Pluggable structure validation strategy. Fixed ASCII patterns are only the first implementation. */
@FunctionalInterface
public interface MultiblockMatcher {
    MultiblockMatch match(LevelReader level, BlockPos anchor, MultiblockRotation rotation,
                          MultiblockDefinition definition);

    default MultiblockMatch match(LevelReader level, BlockPos anchor, Direction facing,
                                 MultiblockDefinition definition) {
        return match(level, anchor, MultiblockRotation.fromFacing(facing), definition);
    }
}
