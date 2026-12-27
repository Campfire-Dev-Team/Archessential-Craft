package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** In-memory registration table for code-defined multiblocks (no datapack loading yet). */
public final class MultiblockRegistry {
    private static final Map<ResourceLocation, MultiblockDefinition> DEFINITIONS =
            Collections.synchronizedMap(new LinkedHashMap<>());

    private MultiblockRegistry() {}

    public static MultiblockDefinition register(MultiblockDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        synchronized (DEFINITIONS) {
            if (DEFINITIONS.containsKey(definition.id()))
                throw new IllegalStateException("Multiblock definition already registered: " + definition.id());
            DEFINITIONS.put(definition.id(), definition);
        }
        return definition;
    }

    public static Optional<MultiblockDefinition> find(ResourceLocation id) {
        return Optional.ofNullable(DEFINITIONS.get(id));
    }

    public static MultiblockDefinition require(ResourceLocation id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown multiblock definition: " + id));
    }

    public static Collection<MultiblockDefinition> all() {
        synchronized (DEFINITIONS) {
            return java.util.List.copyOf(DEFINITIONS.values());
        }
    }
}
