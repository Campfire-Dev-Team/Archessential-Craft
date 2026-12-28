package io.github.SanWhite0.archessential.multiblock;

import java.util.Objects;

/** One upgrade level of a multiblock family. Tier numbers start at 1; higher wins when several match. */
public record TierDefinition(int tier, MultiblockDefinition definition) {
    public TierDefinition {
        if (tier < 1) throw new IllegalArgumentException("Tier numbers start at 1");
        Objects.requireNonNull(definition, "definition");
    }
}
