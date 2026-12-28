package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Reusable controller lifecycle:
 * dirty event -> next server tick -> pure validation -> FORMED / UNFORMED / PENDING.
 * Subclasses own the actual machine state, inventory and capability routing.
 */
public abstract class MultiblockControllerBlockEntity extends BlockEntity {
    public enum StructureState { UNFORMED, FORMED, PENDING }

    public static final int RETRY_INTERVAL_TICKS = 20;

    private StructureState structureState = StructureState.PENDING;
    private boolean structureDirty = true;
    private long nextRetryGameTime;
    private long validationCount;
    @Nullable private Direction lastFacing;
    @Nullable private MultiblockMatch lastMatch;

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

    public final List<MultiblockValidation.Mismatch> structureMismatches() {
        return lastMatch == null ? List.of() : lastMatch.mismatches();
    }

    /** Cheap and idempotent: multiple block mutations in one tick coalesce into one check next tick. */
    public final void markStructureDirty() {
        structureDirty = true;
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
            lastMatch = null;
            nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
            changeState(StructureState.UNFORMED, null);
            return;
        }

        // A formed structure whose footprint is not fully loaded is PENDING, not permanently invalid.
        if (structureState == StructureState.FORMED
                && !(family != null ? family.bounds(worldPosition, facing).isLoaded(level)
                                    : definition.bounds(worldPosition, facing).isLoaded(level))) {
            structureDirty = false;
            lastMatch = null;
            nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
            changeState(StructureState.PENDING, null);
            return;
        }

        if (!structureDirty && (structureState == StructureState.FORMED || now < nextRetryGameTime)) return;
        structureDirty = false;
        MultiblockMatch match;
        if (family != null) {
            match = family.resolve(level, worldPosition, facing);
        } else {
            match = definition.matcher().match(level, worldPosition, facing, definition);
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
        onStructureStateChanged(previous, next, match == null ? null : MultiblockValidation.fromMatch(match));
    }

    private void resetStructureState() {
        structureDirty = true;
        nextRetryGameTime = 0L;
        lastFacing = null;
        lastMatch = null;
        changeState(StructureState.PENDING, null);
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
        if (level instanceof ServerLevel server) MultiblockControllerTracker.add(server, this);
        resetStructureState();
    }

    @Override
    public void load(CompoundTag tag) {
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
