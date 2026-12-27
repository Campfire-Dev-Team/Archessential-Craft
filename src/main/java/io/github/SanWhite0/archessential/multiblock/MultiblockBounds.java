package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;

import java.util.Objects;

/** Inclusive world-space bounds occupied by a rotated pattern. */
public record MultiblockBounds(BlockPos min, BlockPos max) {
    public MultiblockBounds {
        Objects.requireNonNull(min, "min");
        Objects.requireNonNull(max, "max");
        if (min.getX() > max.getX() || min.getY() > max.getY() || min.getZ() > max.getZ())
            throw new IllegalArgumentException("min must not be greater than max");
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public boolean isLoaded(LevelReader level) {
        return level.hasChunksAt(min, max);
    }
}
