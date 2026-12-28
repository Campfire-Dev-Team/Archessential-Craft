package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Objects;

/** Immutable result of one pure structure validation pass. */
public final class MultiblockValidation {
    public enum Status { FORMED, INVALID, NOT_LOADED }

    public record Mismatch(BlockPos worldPos, char token, BlockPredicate expected, BlockState actual, Kind kind) {
        public enum Kind { MISSING_BLOCK, EXTRA_BLOCK, WRONG_BLOCK, MODULE_INCOMPLETE }

        public Mismatch {
            Objects.requireNonNull(worldPos, "worldPos");
            Objects.requireNonNull(expected, "expected");
            Objects.requireNonNull(actual, "actual");
            Objects.requireNonNull(kind, "kind");
        }

        /** Legacy four-argument constructor; unclassified callers get WRONG_BLOCK. */
        public Mismatch(BlockPos worldPos, char token, BlockPredicate expected, BlockState actual) {
            this(worldPos, token, expected, actual, Kind.WRONG_BLOCK);
        }
    }

    private final MultiblockDefinition definition;
    private final BlockPos anchor;
    private final MultiblockRotation rotation;
    private final Status status;
    private final List<BlockPos> parts;
    private final List<Mismatch> mismatches;

    private MultiblockValidation(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation,
                                 Status status, List<BlockPos> parts, List<Mismatch> mismatches) {
        this.definition = definition;
        this.anchor = anchor;
        this.rotation = rotation;
        this.status = status;
        this.parts = List.copyOf(parts);
        this.mismatches = List.copyOf(mismatches);
    }

    static MultiblockValidation formed(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation,
                                       List<BlockPos> parts) {
        return new MultiblockValidation(definition, anchor, rotation, Status.FORMED, parts, List.of());
    }

    static MultiblockValidation invalid(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation,
                                        List<BlockPos> parts, List<Mismatch> mismatches) {
        return new MultiblockValidation(definition, anchor, rotation, Status.INVALID, parts, mismatches);
    }

    static MultiblockValidation notLoaded(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation) {
        return new MultiblockValidation(definition, anchor, rotation, Status.NOT_LOADED, List.of(), List.of());
    }

    /** Compatibility view of a rich match for existing v1 callers. */
    public static MultiblockValidation fromMatch(MultiblockMatch match) {
        Objects.requireNonNull(match, "match");
        Status status = switch (match.status()) {
            case FORMED -> Status.FORMED;
            case INVALID -> Status.INVALID;
            case NOT_LOADED -> Status.NOT_LOADED;
        };
        return new MultiblockValidation(match.definition(), match.anchor(), match.rotation(), status,
                match.parts(), match.mismatches());
    }

    public MultiblockDefinition definition() { return definition; }
    public BlockPos anchor() { return anchor; }
    public MultiblockRotation rotation() { return rotation; }
    public Status status() { return status; }
    public boolean isFormed() { return status == Status.FORMED; }
    public boolean isInvalid() { return status == Status.INVALID; }
    public boolean isNotLoaded() { return status == Status.NOT_LOADED; }
    /** All matched/candidate cell positions; empty only when the bounding box is not loaded. */
    public List<BlockPos> parts() { return parts; }
    public List<Mismatch> mismatches() { return mismatches; }

    public static String describeMismatch(Mismatch mismatch) {
        Objects.requireNonNull(mismatch, "mismatch");
        return mismatch.kind() + " " + mismatch.worldPos() + " token '" + mismatch.token() + "': expected "
                + mismatch.expected().describe() + ", got " + mismatch.actual().getBlock();
    }
}
