package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Objects;

/**
 * Rich, immutable result of one structure match attempt.
 * Legacy callers can keep using {@link MultiblockValidation}; new code should prefer this type.
 */
public final class MultiblockMatch {
    public enum Status { FORMED, INVALID, NOT_LOADED }

    public record MatchedModule(String id, List<BlockPos> positions) {
        public MatchedModule {
            Objects.requireNonNull(id, "id");
            positions = List.copyOf(positions);
        }
    }

    /** A position that another formed controller already owns. */
    public record ClaimConflict(BlockPos position, BlockPos owner) {
        public ClaimConflict {
            Objects.requireNonNull(position, "position");
            Objects.requireNonNull(owner, "owner");
        }
    }

    private final Status status;
    private final MultiblockDefinition definition;
    private final BlockPos anchor;
    private final MultiblockRotation rotation;
    private final int tier;
    private final List<BlockPos> parts;
    private final List<MultiblockValidation.Mismatch> mismatches;
    private final List<MatchedModule> matchedModules;
    private final List<ClaimConflict> claimConflicts;
    private final boolean allTiersFailed;

    private MultiblockMatch(Status status, MultiblockDefinition definition, BlockPos anchor,
                            MultiblockRotation rotation, int tier, List<BlockPos> parts,
                            List<MultiblockValidation.Mismatch> mismatches, List<MatchedModule> matchedModules,
                            List<ClaimConflict> claimConflicts, boolean allTiersFailed) {
        this.status = Objects.requireNonNull(status, "status");
        this.definition = Objects.requireNonNull(definition, "definition");
        this.anchor = Objects.requireNonNull(anchor, "anchor");
        this.rotation = Objects.requireNonNull(rotation, "rotation");
        this.tier = tier;
        this.parts = List.copyOf(parts);
        this.mismatches = List.copyOf(mismatches);
        this.matchedModules = List.copyOf(matchedModules);
        this.claimConflicts = List.copyOf(claimConflicts);
        this.allTiersFailed = allTiersFailed;
    }

    static MultiblockMatch formed(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation,
                                  List<BlockPos> parts) {
        return new MultiblockMatch(Status.FORMED, definition, anchor, rotation, 0,
                parts, List.of(), List.of(), List.of(), false);
    }

    static MultiblockMatch invalid(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation,
                                   List<BlockPos> parts, List<MultiblockValidation.Mismatch> mismatches) {
        return new MultiblockMatch(Status.INVALID, definition, anchor, rotation, 0,
                parts, mismatches, List.of(), List.of(), false);
    }

    static MultiblockMatch notLoaded(MultiblockDefinition definition, BlockPos anchor, MultiblockRotation rotation) {
        return new MultiblockMatch(Status.NOT_LOADED, definition, anchor, rotation, 0,
                List.of(), List.of(), List.of(), List.of(), false);
    }

    /** Copy carrying a resolved tier and optional modules supplied by a family matcher. */
    public MultiblockMatch annotate(int tier, List<MatchedModule> modules) {
        return new MultiblockMatch(status, definition, anchor, rotation, tier, parts, mismatches, modules,
                claimConflicts, allTiersFailed);
    }

    public MultiblockMatch withTier(int tier) {
        return new MultiblockMatch(status, definition, anchor, rotation, tier, parts, mismatches, matchedModules,
                claimConflicts, allTiersFailed);
    }

    /**
     * Marks a formed result as rejected because another controller owns some of its positions.
     * The returned match is INVALID while keeping the candidate tier, parts and matched modules.
     */
    public MultiblockMatch withClaimConflicts(List<ClaimConflict> conflicts) {
        Objects.requireNonNull(conflicts, "conflicts");
        if (conflicts.isEmpty()) return this;
        return new MultiblockMatch(Status.INVALID, definition, anchor, rotation, tier, parts, mismatches,
                matchedModules, conflicts, allTiersFailed);
    }

    /** Marks a family result where every tier candidate failed; the tier/mismatches belong to the nearest candidate. */
    public MultiblockMatch withAllTiersFailed() {
        return new MultiblockMatch(status, definition, anchor, rotation, tier, parts, mismatches,
                matchedModules, claimConflicts, true);
    }

    public Status status() { return status; }
    public boolean isFormed() { return status == Status.FORMED; }
    public boolean isInvalid() { return status == Status.INVALID; }
    public boolean isNotLoaded() { return status == Status.NOT_LOADED; }
    public MultiblockDefinition definition() { return definition; }
    public BlockPos anchor() { return anchor; }
    public MultiblockRotation rotation() { return rotation; }
    /** 0 means a plain definition outside a family. Family tiers start at 1. */
    public int tier() { return tier; }
    public List<BlockPos> parts() { return parts; }
    public List<MultiblockValidation.Mismatch> mismatches() { return mismatches; }
    public List<MatchedModule> matchedModules() { return matchedModules; }
    public List<ClaimConflict> claimConflicts() { return claimConflicts; }
    /** True when a {@link MultiblockFamily} tried every tier and none formed. */
    public boolean allTiersFailed() { return allTiersFailed; }
}
