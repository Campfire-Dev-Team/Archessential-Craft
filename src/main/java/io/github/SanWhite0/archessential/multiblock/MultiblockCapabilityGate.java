package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Lazy, gated capability storage for a machine controller.
 * Providers are only resolved while {@code open} is true (usually {@code isFormed}); every cached
 * LazyOptional is invalidated by {@link #invalidate()}. A provider registered without a side is a
 * wildcard for queries from any side (including null); a sided registration takes precedence for
 * that exact side and does not leak to other sides.
 */
public final class MultiblockCapabilityGate {
    private final BooleanSupplier open;
    private final Map<Capability<?>, Supplier<?>> anySide = new LinkedHashMap<>();
    private final Map<SideRegistration, Supplier<?>> sided = new LinkedHashMap<>();
    private final Map<Query, LazyOptional<?>> active = new LinkedHashMap<>();

    public MultiblockCapabilityGate(BooleanSupplier open) {
        this.open = Objects.requireNonNull(open, "open");
    }

    public <T> void register(Capability<T> capability, Supplier<T> provider) {
        Objects.requireNonNull(capability, "capability");
        Objects.requireNonNull(provider, "provider");
        anySide.put(capability, provider);
    }

    public <T> void register(Capability<T> capability, Direction side, Supplier<T> provider) {
        Objects.requireNonNull(capability, "capability");
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(provider, "provider");
        sided.put(new SideRegistration(capability, side), provider);
    }

    @SuppressWarnings("unchecked")
    public <T> LazyOptional<T> get(Capability<T> capability, @Nullable Direction side) {
        Objects.requireNonNull(capability, "capability");
        Query query = new Query(capability, side);
        LazyOptional<?> existing = active.get(query);
        if (existing != null && existing.isPresent()) return (LazyOptional<T>) existing;

        Supplier<?> provider = providerFor(capability, side);
        if (provider == null || !open.getAsBoolean()) {
            if (existing != null) {
                existing.invalidate();
                active.remove(query);
            }
            return LazyOptional.empty();
        }
        LazyOptional<T> created = LazyOptional.of(() -> (T) provider.get());
        active.put(query, created);
        return created;
    }

    @Nullable
    private Supplier<?> providerFor(Capability<?> capability, @Nullable Direction side) {
        if (side != null) {
            Supplier<?> exact = sided.get(new SideRegistration(capability, side));
            if (exact != null) return exact;
        }
        return anySide.get(capability);
    }

    /** Invalidates every live view; the next permitted query creates a fresh LazyOptional. */
    public void invalidate() {
        for (LazyOptional<?> optional : active.values()) optional.invalidate();
        active.clear();
    }

    public boolean isOpen() {
        return open.getAsBoolean();
    }

    private record SideRegistration(Capability<?> capability, Direction side) {}

    private record Query(Capability<?> capability, @Nullable Direction side) {}
}
