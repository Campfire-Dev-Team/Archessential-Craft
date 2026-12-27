package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Fixed ASCII pattern, bottom-up. Each layer has rows ordered north-to-south;
 * characters in a row go west-to-east. The anchor token defaults to {@code C}.
 */
public final class MultiblockPattern {
    /** Keeps a first version bounded to a 5x5x5 budget while still allowing non-cubic cuboids. */
    public static final int MAX_CELLS = 125;

    public record Cell(int x, int y, int z, char token, BlockPredicate predicate) {}

    private final int width;
    private final int height;
    private final int depth;
    private final int anchorX;
    private final int anchorY;
    private final int anchorZ;
    private final List<Cell> cells;

    private MultiblockPattern(int width, int height, int depth, int anchorX, int anchorY, int anchorZ, List<Cell> cells) {
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.cells = List.copyOf(cells);
    }

    public static Builder builder() {
        return new Builder();
    }

    public int width() { return width; }
    public int height() { return height; }
    public int depth() { return depth; }
    public int anchorX() { return anchorX; }
    public int anchorY() { return anchorY; }
    public int anchorZ() { return anchorZ; }
    public List<Cell> cells() { return cells; }

    public BlockPos worldPosition(BlockPos anchor, Cell cell, MultiblockRotation rotation) {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(cell, "cell");
        Objects.requireNonNull(rotation, "rotation");
        int dx = cell.x() - anchorX;
        int dz = cell.z() - anchorZ;
        return new BlockPos(
                anchor.getX() + rotation.rotateX(dx, dz),
                anchor.getY() + cell.y() - anchorY,
                anchor.getZ() + rotation.rotateZ(dx, dz));
    }

    public List<BlockPos> worldPositions(BlockPos anchor, MultiblockRotation rotation) {
        return cells.stream().map(cell -> worldPosition(anchor, cell, rotation)).toList();
    }

    public MultiblockBounds worldBounds(BlockPos anchor, MultiblockRotation rotation) {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(rotation, "rotation");
        int minDx = -anchorX, maxDx = width - 1 - anchorX;
        int minDz = -anchorZ, maxDz = depth - 1 - anchorZ;
        int minRx = Integer.MAX_VALUE, maxRx = Integer.MIN_VALUE;
        int minRz = Integer.MAX_VALUE, maxRz = Integer.MIN_VALUE;
        for (int dx : new int[]{minDx, maxDx}) {
            for (int dz : new int[]{minDz, maxDz}) {
                int rx = rotation.rotateX(dx, dz);
                int rz = rotation.rotateZ(dx, dz);
                minRx = Math.min(minRx, rx);
                maxRx = Math.max(maxRx, rx);
                minRz = Math.min(minRz, rz);
                maxRz = Math.max(maxRz, rz);
            }
        }
        return new MultiblockBounds(
                new BlockPos(anchor.getX() + minRx, anchor.getY() - anchorY, anchor.getZ() + minRz),
                new BlockPos(anchor.getX() + maxRx, anchor.getY() + height - 1 - anchorY, anchor.getZ() + maxRz));
    }

    public static final class Builder {
        private final List<List<String>> layers = new ArrayList<>();
        private final Map<Character, BlockPredicate> tokens = new LinkedHashMap<>();
        private char anchorToken = 'C';

        public Builder layer(String... rows) {
            Objects.requireNonNull(rows, "rows");
            if (rows.length == 0) throw new IllegalArgumentException("A layer needs at least one row");
            layers.add(List.of(rows));
            return this;
        }

        public Builder anchor(char token) {
            this.anchorToken = token;
            return this;
        }

        public Builder where(char token, BlockPredicate predicate) {
            Objects.requireNonNull(predicate, "predicate");
            if (tokens.put(token, predicate) != null)
                throw new IllegalArgumentException("Token '" + token + "' is already mapped");
            return this;
        }

        public Builder where(char token, Block block) {
            return where(token, BlockPredicate.block(block));
        }

        public Builder where(char token, TagKey<Block> tag) {
            return where(token, BlockPredicate.tag(tag));
        }

        public MultiblockPattern build() {
            if (layers.isEmpty()) throw new IllegalArgumentException("A multiblock pattern needs at least one layer");
            int depth = layers.get(0).size();
            int width = layers.get(0).get(0).length();
            if (width == 0) throw new IllegalArgumentException("Pattern rows must not be empty");
            int height = layers.size();
            long totalCells = (long) width * height * depth;
            if (totalCells > MAX_CELLS)
                throw new IllegalArgumentException("Pattern has " + totalCells + " cells; the limit is " + MAX_CELLS);

            List<Cell> cells = new ArrayList<>((int) totalCells);
            int anchorCount = 0;
            int anchorX = -1, anchorY = -1, anchorZ = -1;
            for (int y = 0; y < height; y++) {
                List<String> layer = layers.get(y);
                if (layer.size() != depth)
                    throw new IllegalArgumentException("Layer " + y + " has " + layer.size() + " rows; expected " + depth);
                for (int z = 0; z < depth; z++) {
                    String row = layer.get(z);
                    if (row.length() != width)
                        throw new IllegalArgumentException("Layer " + y + " row " + z + " has length " + row.length() + "; expected " + width);
                    for (int x = 0; x < width; x++) {
                        char token = row.charAt(x);
                        BlockPredicate predicate = tokens.get(token);
                        if (predicate == null)
                            throw new IllegalArgumentException("No predicate registered for pattern token '" + token + "'");
                        cells.add(new Cell(x, y, z, token, predicate));
                        if (token == anchorToken) {
                            anchorCount++;
                            anchorX = x;
                            anchorY = y;
                            anchorZ = z;
                        }
                    }
                }
            }
            if (anchorCount != 1)
                throw new IllegalArgumentException("Pattern must contain exactly one anchor token '" + anchorToken + "', found " + anchorCount);
            return new MultiblockPattern(width, height, depth, anchorX, anchorY, anchorZ, cells);
        }
    }
}
