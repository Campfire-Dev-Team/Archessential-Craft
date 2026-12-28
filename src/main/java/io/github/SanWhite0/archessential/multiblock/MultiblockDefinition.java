package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;

import java.util.Objects;

/** A registered pattern plus the anchor/rotation convention used to match it in the world. */
public final class MultiblockDefinition {
    private final ResourceLocation id;
    private final MultiblockPattern pattern;
    private final MultiblockMatcher matcher;

    public MultiblockDefinition(ResourceLocation id, MultiblockPattern pattern) {
        this(id, pattern, FixedPatternMatcher.INSTANCE);
    }

    public MultiblockDefinition(ResourceLocation id, MultiblockPattern pattern, MultiblockMatcher matcher) {
        this.id = Objects.requireNonNull(id, "id");
        this.pattern = Objects.requireNonNull(pattern, "pattern");
        this.matcher = Objects.requireNonNull(matcher, "matcher");
    }

    public ResourceLocation id() { return id; }
    public MultiblockPattern pattern() { return pattern; }
    public MultiblockMatcher matcher() { return matcher; }

    public MultiblockBounds bounds(BlockPos anchor, Direction facing) {
        return pattern.worldBounds(anchor, MultiblockRotation.fromFacing(facing));
    }

    public MultiblockValidation validate(LevelReader level, BlockPos anchor, Direction facing) {
        return MultiblockValidation.fromMatch(matcher.match(level, anchor, facing, this));
    }

    public MultiblockMatch match(LevelReader level, BlockPos anchor, Direction facing) {
        return matcher.match(level, anchor, facing, this);
    }
}
