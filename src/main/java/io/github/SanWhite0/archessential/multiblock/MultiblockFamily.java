package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A family of tier definitions that share one controller anchor.
 * Resolution picks the highest tier that matches; lower tiers remain valid fallbacks during upgrades.
 * The controller block itself is deliberately not part of tier migration: only structure parts change.
 */
public final class MultiblockFamily {
    private final ResourceLocation id;
    private final List<TierDefinition> tiers;

    public MultiblockFamily(ResourceLocation id, List<TierDefinition> tiers) {
        this.id = Objects.requireNonNull(id, "id");
        Objects.requireNonNull(tiers, "tiers");
        if (tiers.isEmpty()) throw new IllegalArgumentException("A multiblock family needs at least one tier");
        Set<Integer> seen = new HashSet<>();
        for (TierDefinition tier : tiers) {
            Objects.requireNonNull(tier, "tier");
            if (!seen.add(tier.tier()))
                throw new IllegalArgumentException("Duplicate tier " + tier.tier() + " in family " + id);
        }
        List<TierDefinition> sorted = new ArrayList<>(tiers);
        sorted.sort(Comparator.comparingInt(TierDefinition::tier).reversed());
        this.tiers = List.copyOf(sorted);
    }

    public ResourceLocation id() { return id; }

    /** Tiers sorted from highest to lowest. */
    public List<TierDefinition> tiers() { return tiers; }

    public MultiblockMatch resolve(LevelReader level, BlockPos anchor, Direction facing) {
        return resolve(level, anchor, MultiblockRotation.fromFacing(facing));
    }

    /**
     * Try candidates from highest tier downward. A matching higher tier wins over any lower fallback;
     * an unloaded higher/lower footprint returns NOT_LOADED (pending) instead of guessing;
     * if everything is invalid, return the candidate with the fewest mismatches (ties keep the higher tier).
     */
    public MultiblockMatch resolve(LevelReader level, BlockPos anchor, MultiblockRotation rotation) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(rotation, "rotation");
        MultiblockMatch bestInvalid = null;
        for (TierDefinition tier : tiers) {
            MultiblockDefinition definition = tier.definition();
            MultiblockMatch result = definition.matcher().match(level, anchor, rotation, definition);
            if (result.status() == MultiblockMatch.Status.FORMED) return result.withTier(tier.tier());
            if (result.status() == MultiblockMatch.Status.NOT_LOADED) return result.withTier(tier.tier());
            if (bestInvalid == null || result.mismatches().size() < bestInvalid.mismatches().size())
                bestInvalid = result.withTier(tier.tier());
        }
        return Objects.requireNonNull(bestInvalid).withAllTiersFailed();
    }

    /** Union of all tier footprints; used by the controller for chunk-loaded checks. */
    public MultiblockBounds bounds(BlockPos anchor, Direction facing) {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(facing, "facing");
        MultiblockBounds union = null;
        for (TierDefinition tier : tiers) {
            MultiblockBounds bounds = tier.definition().bounds(anchor, facing);
            if (union == null) {
                union = bounds;
            } else {
                BlockPos min = new BlockPos(
                        Math.min(union.min().getX(), bounds.min().getX()),
                        Math.min(union.min().getY(), bounds.min().getY()),
                        Math.min(union.min().getZ(), bounds.min().getZ()));
                BlockPos max = new BlockPos(
                        Math.max(union.max().getX(), bounds.max().getX()),
                        Math.max(union.max().getY(), bounds.max().getY()),
                        Math.max(union.max().getZ(), bounds.max().getZ()));
                union = new MultiblockBounds(min, max);
            }
        }
        return Objects.requireNonNull(union);
    }
}
