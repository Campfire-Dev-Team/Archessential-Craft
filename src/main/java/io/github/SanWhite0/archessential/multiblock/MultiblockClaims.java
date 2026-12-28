package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runtime-only ownership registry: a formed controller claims every position in its matched footprint
 * (required cells and present optional modules, plus its anchor). Claims are released when the
 * controller stops being formed, unloads, or is removed. They are not persisted; reloaded controllers
 * revalidate and claim again. First formed controller wins; overlapping candidates are rejected.
 * Server-thread only, like {@link MultiblockControllerTracker}.
 */
final class MultiblockClaims {
    private static final Map<ServerLevel, Map<BlockPos, MultiblockControllerBlockEntity>> CLAIMS =
            new IdentityHashMap<>();

    private MultiblockClaims() {}

    static List<MultiblockMatch.ClaimConflict> conflicts(ServerLevel level, MultiblockControllerBlockEntity owner,
                                                         Collection<BlockPos> positions) {
        Map<BlockPos, MultiblockControllerBlockEntity> claims = CLAIMS.get(level);
        if (claims == null || positions.isEmpty()) return List.of();
        List<MultiblockMatch.ClaimConflict> conflicts = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos pos : positions) {
            if (!seen.add(pos)) continue;
            MultiblockControllerBlockEntity current = claims.get(pos);
            if (current != null && current != owner) {
                if (current.isRemoved()) {
                    // Defensive cleanup for a controller that bypassed the normal release hooks.
                    claims.remove(pos);
                    continue;
                }
                conflicts.add(new MultiblockMatch.ClaimConflict(pos, current.getBlockPos()));
            }
        }
        return List.copyOf(conflicts);
    }

    /** Atomically replaces the owner's claim set; positions are immutable copies. */
    static void replace(ServerLevel level, MultiblockControllerBlockEntity owner, Collection<BlockPos> positions) {
        release(level, owner);
        if (positions.isEmpty()) return;
        Map<BlockPos, MultiblockControllerBlockEntity> claims =
                CLAIMS.computeIfAbsent(level, ignored -> new HashMap<>());
        for (BlockPos pos : positions) claims.put(pos.immutable(), owner);
    }

    static void release(ServerLevel level, MultiblockControllerBlockEntity owner) {
        Map<BlockPos, MultiblockControllerBlockEntity> claims = CLAIMS.get(level);
        if (claims == null) return;
        claims.values().removeIf(current -> current == owner);
        if (claims.isEmpty()) CLAIMS.remove(level);
    }

    static void clear(ServerLevel level) {
        if (level != null) CLAIMS.remove(level);
    }

    @Nullable
    static BlockPos ownerOf(ServerLevel level, BlockPos position) {
        Map<BlockPos, MultiblockControllerBlockEntity> claims = CLAIMS.get(level);
        if (claims == null) return null;
        MultiblockControllerBlockEntity owner = claims.get(position);
        return owner == null ? null : owner.getBlockPos();
    }
}
