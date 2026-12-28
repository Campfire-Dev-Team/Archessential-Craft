package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import java.util.Objects;

/**
 * Legacy facade over the pluggable matcher API. New code can call {@code definition.matcher()}
 * or the family resolver and receive a {@link MultiblockMatch}.
 */
public final class MultiblockValidator {
    private MultiblockValidator() {}

    public static MultiblockValidation validate(LevelReader level, BlockPos anchor, MultiblockRotation rotation,
                                                MultiblockDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        return MultiblockValidation.fromMatch(definition.matcher().match(level, anchor, rotation, definition));
    }

    public static MultiblockValidation validate(LevelReader level, BlockPos anchor,
                                                Direction facing,
                                                MultiblockDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        return MultiblockValidation.fromMatch(definition.matcher().match(level, anchor, facing, definition));
    }
}
