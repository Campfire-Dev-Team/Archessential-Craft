package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** A stateless rule deciding whether a block state is accepted by one pattern token. */
@FunctionalInterface
public interface BlockPredicate {
    boolean matches(BlockState state);

    default String describe() {
        return "custom block predicate";
    }

    static BlockPredicate block(Block block) {
        Objects.requireNonNull(block, "block");
        String name = String.valueOf(ForgeRegistries.BLOCKS.getKey(block));
        return new BlockPredicate() {
            @Override public boolean matches(BlockState state) { return state.is(block); }
            @Override public String describe() { return "block " + name; }
        };
    }

    static BlockPredicate tag(TagKey<Block> tag) {
        Objects.requireNonNull(tag, "tag");
        return new BlockPredicate() {
            @Override public boolean matches(BlockState state) { return state.is(tag); }
            @Override public String describe() { return "tag #" + tag.location(); }
        };
    }

    static BlockPredicate anyOf(BlockPredicate... predicates) {
        List<BlockPredicate> copy = Arrays.stream(Objects.requireNonNull(predicates, "predicates"))
                .map(p -> Objects.requireNonNull(p, "predicate"))
                .toList();
        if (copy.isEmpty()) throw new IllegalArgumentException("anyOf needs at least one predicate");
        return new BlockPredicate() {
            @Override public boolean matches(BlockState state) {
                for (BlockPredicate predicate : copy) if (predicate.matches(state)) return true;
                return false;
            }
            @Override public String describe() {
                return copy.stream().map(BlockPredicate::describe).collect(Collectors.joining(" or ", "(", ")"));
            }
        };
    }

    static BlockPredicate air() {
        return new BlockPredicate() {
            @Override public boolean matches(BlockState state) { return state.isAir(); }
            @Override public String describe() { return "air"; }
        };
    }

    static BlockPredicate any() {
        return new BlockPredicate() {
            @Override public boolean matches(BlockState state) { return true; }
            @Override public String describe() { return "any block"; }
        };
    }
}
