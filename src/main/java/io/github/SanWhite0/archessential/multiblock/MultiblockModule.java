package io.github.SanWhite0.archessential.multiblock;

import java.util.Objects;

/**
 * An optional fixed-position add-on group identified by one token in a pattern.
 * All of its cells must be present together, or all must match the absent predicate (air by default).
 */
public record MultiblockModule(String id, char token, BlockPredicate present, BlockPredicate absent) {
    public MultiblockModule {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Optional module id must not be blank");
        Objects.requireNonNull(present, "present");
        Objects.requireNonNull(absent, "absent");
    }
}
