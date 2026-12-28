package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Reusable controller lifecycle:
 * dirty event -> next server tick -> pure validation -> FORMED / UNFORMED / PENDING.
 * Subclasses own the actual machine state, inventory and capability routing.
 */
public abstract class MultiblockControllerBlockEntity extends BlockEntity {
    public enum StructureState { UNFORMED, FORMED, PENDING }

    public static final int RETRY_INTERVAL_TICKS = 20;
    /** Upper bound of full structure validations started per server tick per level. */
    public static final int MAX_VALIDATIONS_PER_TICK = 64;

    private StructureState structureState = StructureState.PENDING;
    private boolean structureDirty = true;
    private long nextRetryGameTime;
    private long validationCount;
    @Nullable private Direction lastFacing;
    @Nullable private MultiblockMatch lastMatch;
    private final MultiblockCapabilityGate capabilities = new MultiblockCapabilityGate(this::isFormed);
    private final Set<BlockPos> boundPorts = new LinkedHashSet<>();
    private final Set<BlockPos> changedPositions = new LinkedHashSet<>();
    private StructureState syncedState = StructureState.PENDING;
    private int syncedTier;
    private List<String> syncedModules = List.of();

    protected MultiblockControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Override for a plain single-pattern definition. May return null when using a family. */
    protected ResourceLocation structureDefinitionId() {
        return null;
    }

    /** Override for a tiered family. Takes precedence over {@link #structureDefinitionId()}. */
    protected ResourceLocation structureFamilyId() {
        return null;
    }

    /** Override from the controller block's facing property. Canonical orientation is NORTH. */
    protected Direction structureFacing() {
        return Direction.NORTH;
    }

    public final StructureState structureState() {
        return structureState;
    }

    public final boolean isFormed() {
        return structureState == StructureState.FORMED;
    }

    /** Register gated providers here; the base class invalidates them whenever the structure state changes. */
    protected final MultiblockCapabilityGate capabilities() {
        return capabilities;
    }

    /** Use from tier/module callbacks when the exposed capability view itself changes. */
    protected final void invalidateCapabilities() {
        capabilities.invalidate();
        invalidatePortCapabilities();
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        return capabilities.get(capability, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        capabilities.invalidate();
        invalidatePortCapabilities();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        capabilities.invalidate();
        invalidatePortCapabilities();
    }

    @Nullable
    public final MultiblockValidation lastValidation() {
        return lastMatch == null ? null : MultiblockValidation.fromMatch(lastMatch);
    }

    /** Rich match result including tier and matched modules. */
    @Nullable
    public final MultiblockMatch lastMatch() {
        return lastMatch;
    }

    /** 0 for a plain definition or when not formed; family tier number (1+) otherwise. */
    public final int currentTier() {
        return structureState == StructureState.FORMED && lastMatch != null ? lastMatch.tier() : 0;
    }

    /** Last summary sent to (or received from) the client; client code must not use server validator state. */
    public final StructureState syncedStructureState() { return syncedState; }
    public final int syncedTier() { return syncedTier; }
    public final List<String> syncedModules() { return syncedModules; }

    public final List<MultiblockValidation.Mismatch> structureMismatches() {
        return lastMatch == null ? List.of() : lastMatch.mismatches();
    }

    /** Cheap and idempotent: multiple block mutations in one tick coalesce into one check next tick. */
    public final void markStructureDirty() {
        structureDirty = true;
    }

    /** Called by the tracker for block events inside this controller's footprint; filtered at tick time. */
    final void noteBlockChanged(BlockPos pos) {
        changedPositions.add(pos.immutable());
    }

    /** Diagnostics/tests: number of full validator passes executed by this controller. */
    public final long structureValidationCount() {
        return validationCount;
    }

    public final void tickStructure() {
        if (level == null || level.isClientSide) return;
        Direction facing = facingOrDefault();
        if (lastFacing != facing) {
            lastFacing = facing;
            structureDirty = true;
        }
        long now = level.getGameTime();
        ResourceLocation familyId = structureFamilyId();
        ResourceLocation definitionId = structureDefinitionId();
        MultiblockFamily family = familyId == null ? null : MultiblockRegistry.findFamily(familyId).orElse(null);
        MultiblockDefinition definition = familyId == null && definitionId != null
                ? MultiblockRegistry.find(definitionId).orElse(null) : null;
        if (familyId != null ? family == null : definitionId == null || definition == null) {
            structureDirty = false;
            changedPositions.clear();
            lastMatch = null;
            nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
            changeState(StructureState.UNFORMED, null);
            releaseClaims();
            refreshPorts(null);
            return;
        }

        // A formed structure whose footprint is not fully loaded is PENDING, not permanently invalid.
        if (structureState == StructureState.FORMED
                && !(family != null ? family.bounds(worldPosition, facing).isLoaded(level)
                                    : definition.bounds(worldPosition, facing).isLoaded(level))) {
            structureDirty = false;
            changedPositions.clear();
            lastMatch = null;
            nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
            changeState(StructureState.PENDING, null);
            releaseClaims();
            refreshPorts(null);
            return;
        }

        boolean retryDue = structureState != StructureState.FORMED && now >= nextRetryGameTime;
        if (!structureDirty && changedPositions.isEmpty() && !retryDue) return;
        if (!structureDirty && structureState == StructureState.FORMED
                && changedPositionsStillMatch()) {
            changedPositions.clear();
            return;
        }
        if (!(level instanceof ServerLevel server)) return;
        if (!MultiblockControllerTracker.tryAcquireValidation(server, now)) return;
        structureDirty = false;
        changedPositions.clear();
        MultiblockMatch match;
        if (family != null) {
            match = family.resolve(level, worldPosition, facing);
        } else {
            match = definition.matcher().match(level, worldPosition, facing, definition);
        }
        if (match.isFormed()) {
            List<MultiblockMatch.ClaimConflict> conflicts =
                    MultiblockClaims.conflicts(server, this, claimPositions(match));
            if (!conflicts.isEmpty()) match = match.withClaimConflicts(conflicts);
        }
        validationCount++;
        MultiblockMatch previousMatch = lastMatch;
        StructureState previousState = structureState;
        lastMatch = match;
        switch (match.status()) {
            case FORMED -> changeState(StructureState.FORMED, match);
            case INVALID -> {
                nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
                changeState(StructureState.UNFORMED, match);
            }
            case NOT_LOADED -> {
                nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
                changeState(StructureState.PENDING, match);
            }
        }
        if (structureState == StructureState.FORMED) {
            MultiblockClaims.replace(server, this, claimPositions(match));
        } else {
            MultiblockClaims.release(server, this);
        }
        refreshPorts(match);
        if (previousState == StructureState.FORMED && structureState == StructureState.FORMED
                && previousMatch != null && previousMatch.isFormed() && previousMatch.tier() != match.tier()) {
            onTierChanged(previousMatch.tier(), match.tier(), match);
        }
        if (previousState == StructureState.FORMED && structureState == StructureState.FORMED && previousMatch != null) {
            List<MultiblockMatch.MatchedModule> previousModules = previousMatch.matchedModules();
            if (!previousModules.equals(match.matchedModules())) {
                onMatchedModulesChanged(previousModules, match.matchedModules(), match);
            }
        }
        syncIfChanged();
    }

    /** Called only when the lifecycle state actually changes; never destructive on PENDING. */
    protected void onStructureStateChanged(StructureState previous, StructureState current,
                                           @Nullable MultiblockValidation validation) {}

    /** Formed -> formed tier transition: the controller stayed valid while its structure parts were upgraded. */
    protected void onTierChanged(int previousTier, int currentTier, MultiblockMatch match) {}

    /**
     * Formed -> formed optional module change (a cap added, removed or replaced).
     * Forming/breaking transitions are reported via {@link #onStructureStateChanged}; read the modules from
     * {@link #lastMatch()} there.
     */
    protected void onMatchedModulesChanged(List<MultiblockMatch.MatchedModule> previousModules,
                                           List<MultiblockMatch.MatchedModule> currentModules,
                                           MultiblockMatch match) {}

    /**
     * Override when the view exposed through ports depends on the port or its side. Returning a
     * LazyOptional backed by the controller's authoritative storage keeps ports as pure proxies.
     */
    protected <T> LazyOptional<T> providePortCapability(Capability<T> capability, @Nullable Direction side,
                                                        MultiblockPortBlockEntity port) {
        return getCapability(capability, side);
    }

    @Nullable
    <T> T resolvePortCapability(Capability<T> capability, @Nullable Direction side, MultiblockPortBlockEntity port) {
        if (!isFormed() || level == null || level.isClientSide) return null;
        MultiblockPortKind<?> kind = port.kind();
        if (kind == null || !kind.matches(capability)) return null;
        return providePortCapability(capability, side, port).resolve().orElse(null);
    }

    private void refreshPorts(@Nullable MultiblockMatch match) {
        if (level == null || level.isClientSide) {
            boundPorts.clear();
            return;
        }
        Set<BlockPos> next = new LinkedHashSet<>();
        if (match != null && match.isFormed()) {
            for (BlockPos pos : match.parts()) {
                if (pos.equals(worldPosition) || !level.hasChunkAt(pos)) continue;
                if (level.getBlockState(pos).getBlock() instanceof MultiblockPortBlock
                        && level.getBlockEntity(pos) instanceof MultiblockPortBlockEntity port) {
                    port.bind(worldPosition);
                    next.add(pos);
                }
            }
        }
        for (BlockPos pos : boundPorts) {
            if (next.contains(pos) || !level.hasChunkAt(pos)) continue;
            if (level.getBlockEntity(pos) instanceof MultiblockPortBlockEntity port) port.unbind(worldPosition);
        }
        boundPorts.clear();
        boundPorts.addAll(next);
    }

    private void invalidatePortCapabilities() {
        if (level == null) return;
        for (BlockPos pos : boundPorts) {
            if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof MultiblockPortBlockEntity port) {
                port.invalidateCapabilities();
            }
        }
    }

    private void releasePorts() {
        if (level != null) {
            for (BlockPos pos : boundPorts) {
                if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof MultiblockPortBlockEntity port) {
                    port.unbind(worldPosition);
                }
            }
        }
        boundPorts.clear();
    }

    private Set<BlockPos> claimPositions(MultiblockMatch match) {
        Set<BlockPos> positions = new LinkedHashSet<>();
        positions.add(worldPosition);
        positions.addAll(match.parts());
        return positions;
    }

    private void releaseClaims() {
        if (level instanceof ServerLevel server) MultiblockClaims.release(server, this);
    }

    /**
     * A formed fixed-pattern structure only needs a full revalidation when a changed position no longer
     * satisfies what it is expected to be right now. Neighbor notifications for positions that still
     * match (including present optional modules and absent cells) are dropped without scanning the structure.
     * Custom matchers and unknown positions stay conservative and always revalidate.
     */
    private boolean changedPositionsStillMatch() {
        if (lastMatch == null || !lastMatch.isFormed() || level == null) return false;
        MultiblockDefinition definition = lastMatch.definition();
        if (definition.matcher() != FixedPatternMatcher.INSTANCE) return false;
        MultiblockPattern pattern = definition.pattern();
        MultiblockMatch match = lastMatch;
        for (BlockPos pos : changedPositions) {
            MultiblockPattern.Cell cell = pattern.cellAt(match.anchor(), pos, match.rotation());
            if (cell == null) return false;
            BlockPredicate expected;
            if (cell.optionalModule() == null) {
                expected = cell.predicate();
            } else {
                MultiblockModule module = pattern.optionalModule(cell.optionalModule());
                if (module == null) return false;
                boolean present = match.matchedModules().stream()
                        .anyMatch(matched -> matched.id().equals(module.id()));
                expected = present ? module.present() : module.absent();
            }
            if (!expected.matches(level.getBlockState(pos))) return false;
        }
        return true;
    }

    final boolean isBlockPotentiallyRelevant(BlockPos pos) {
        if (level == null || pos.equals(worldPosition)) return false;
        Direction facing = facingOrDefault();
        ResourceLocation familyId = structureFamilyId();
        if (familyId != null) {
            MultiblockFamily family = MultiblockRegistry.findFamily(familyId).orElse(null);
            return family != null && family.bounds(worldPosition, facing).contains(pos);
        }
        ResourceLocation definitionId = structureDefinitionId();
        MultiblockDefinition definition = definitionId == null ? null
                : MultiblockRegistry.find(definitionId).orElse(null);
        return definition != null && definition.bounds(worldPosition, facing).contains(pos);
    }

    private Direction facingOrDefault() {
        Direction facing = structureFacing();
        return facing == null ? Direction.NORTH : facing;
    }

    private void changeState(StructureState next, @Nullable MultiblockMatch match) {
        StructureState previous = structureState;
        if (previous == next) return;
        structureState = next;
        capabilities.invalidate();
        invalidatePortCapabilities();
        onStructureStateChanged(previous, next, match == null ? null : MultiblockValidation.fromMatch(match));
        syncIfChanged();
    }

    private void syncIfChanged() {
        if (!(level instanceof ServerLevel server)) return;
        StructureState state = structureState;
        int tier = state == StructureState.FORMED && lastMatch != null ? lastMatch.tier() : 0;
        List<String> modules = state == StructureState.FORMED && lastMatch != null
                ? lastMatch.matchedModules().stream().map(MultiblockMatch.MatchedModule::id).toList()
                : List.of();
        if (state == syncedState && tier == syncedTier && modules.equals(syncedModules)) return;
        syncedState = state;
        syncedTier = tier;
        syncedModules = List.copyOf(modules);
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("SyncState", structureState.name());
        tag.putInt("SyncTier", currentTier());
        ListTag modules = new ListTag();
        if (structureState == StructureState.FORMED && lastMatch != null) {
            for (MultiblockMatch.MatchedModule module : lastMatch.matchedModules()) {
                modules.add(StringTag.valueOf(module.id()));
            }
        }
        tag.put("SyncModules", modules);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Reads the summary-only client payload; safe on both sides and intentionally ignores gameplay fields. */
    void readSyncedTag(CompoundTag tag) {
        StructureState parsed;
        try {
            parsed = StructureState.valueOf(tag.getString("SyncState"));
        } catch (IllegalArgumentException invalidState) {
            parsed = StructureState.PENDING;
        }
        syncedState = parsed;
        syncedTier = Math.max(0, tag.getInt("SyncTier"));
        ListTag modules = tag.getList("SyncModules", Tag.TAG_STRING);
        List<String> ids = new ArrayList<>(modules.size());
        for (int i = 0; i < modules.size(); i++) ids.add(modules.getString(i));
        syncedModules = List.copyOf(ids);
    }

    private void resetStructureState() {
        structureDirty = true;
        nextRetryGameTime = 0L;
        lastFacing = null;
        lastMatch = null;
        changedPositions.clear();
        releaseClaims();
        changeState(StructureState.PENDING, null);
        boundPorts.clear();
    }

    @Override
    public void setLevel(Level level) {
        if (this.level instanceof ServerLevel old) MultiblockControllerTracker.remove(old, this);
        super.setLevel(level);
        if (level instanceof ServerLevel server) MultiblockControllerTracker.add(server, this);
        structureDirty = true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) return;
        if (level instanceof ServerLevel server) MultiblockControllerTracker.add(server, this);
        resetStructureState();
    }

    @Override
    public void load(CompoundTag tag) {
        if (level != null && level.isClientSide) {
            super.load(tag);
            readSyncedTag(tag);
            return;
        }
        super.load(tag);
        resetStructureState();
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        if (level instanceof ServerLevel server) MultiblockControllerTracker.add(server, this);
        structureDirty = true;
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) MultiblockControllerTracker.remove(server, this);
        capabilities.invalidate();
        releasePorts();
        releaseClaims();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel server) MultiblockControllerTracker.remove(server, this);
        super.onChunkUnloaded();
        resetStructureState();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MultiblockControllerBlockEntity controller) {
        controller.tickStructure();
    }
}
