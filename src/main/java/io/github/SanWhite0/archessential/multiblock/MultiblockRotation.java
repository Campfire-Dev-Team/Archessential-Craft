package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.Direction;

/** Horizontal clockwise rotation around the controller anchor; canonical front is NORTH. */
public enum MultiblockRotation {
    NONE(0),
    CLOCKWISE_90(1),
    CLOCKWISE_180(2),
    CLOCKWISE_270(3);

    private final int quarterTurns;

    MultiblockRotation(int quarterTurns) {
        this.quarterTurns = quarterTurns;
    }

    public int rotateX(int x, int z) {
        return switch (quarterTurns) {
            case 1 -> -z;
            case 2 -> -x;
            case 3 -> z;
            default -> x;
        };
    }

    public int rotateZ(int x, int z) {
        return switch (quarterTurns) {
            case 1 -> x;
            case 2 -> -z;
            case 3 -> -x;
            default -> z;
        };
    }

    public static MultiblockRotation fromFacing(Direction facing) {
        if (facing == null) return NONE;
        return switch (facing) {
            case EAST -> CLOCKWISE_90;
            case SOUTH -> CLOCKWISE_180;
            case WEST -> CLOCKWISE_270;
            default -> NONE;
        };
    }
}
