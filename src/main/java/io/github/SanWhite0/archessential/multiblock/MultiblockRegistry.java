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
    private static final Map<ResourceLocation, MultiblockFamily> FAMILIES =
            Collections.synchronizedMap(new LinkedHashMap<>());

    private MultiblockRegistry() {}

    public static MultiblockDefinition register(MultiblockDefinition definition) {
        Objects.requireNonNull(definition, "definition");
        synchronized (DEFINITIONS) {
            if (DEFINITIONS.containsKey(definition.id()) || FAMILIES.containsKey(definition.id()))
                throw new IllegalStateException("Multiblock structure id already registered: " + definition.id());
            DEFINITIONS.put(definition.id(), definition);
        }
        return definition;
    }

    public static MultiblockFamily register(MultiblockFamily family) {
        Objects.requireNonNull(family, "family");
        synchronized (FAMILIES) {
            if (DEFINITIONS.containsKey(family.id()) || FAMILIES.containsKey(family.id()))
                throw new IllegalStateException("Multiblock structure id already registered: " + family.id());
            FAMILIES.put(family.id(), family);
        }
        return family;
    }

    public static Optional<MultiblockDefinition> find(ResourceLocation id) {
        return Optional.ofNullable(DEFINITIONS.get(id));
    }

    public static MultiblockDefinition require(ResourceLocation id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException("Unknown multiblock definition: " + id));
    }

    public static Optional<MultiblockFamily> findFamily(ResourceLocation id) {
        return Optional.ofNullable(FAMILIES.get(id));
    }

    public static MultiblockFamily requireFamily(ResourceLocation id) {
        return findFamily(id).orElseThrow(() -> new IllegalArgumentException("Unknown multiblock family: " + id));
    }

    public static Collection<MultiblockDefinition> all() {
        synchronized (DEFINITIONS) {
            return java.util.List.copyOf(DEFINITIONS.values());
        }
    }

    public static Collection<MultiblockFamily> allFamilies() {
        synchronized (FAMILIES) {
            return java.util.List.copyOf(FAMILIES.values());
        }
    }
}
