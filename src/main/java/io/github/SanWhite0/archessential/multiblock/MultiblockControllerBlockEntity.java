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
    @Nullable private MultiblockValidation lastValidation;

    protected MultiblockControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract ResourceLocation structureDefinitionId();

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
        return lastValidation;
    }

    public final List<MultiblockValidation.Mismatch> structureMismatches() {
        return lastValidation == null ? List.of() : lastValidation.mismatches();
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
        MultiblockDefinition definition = MultiblockRegistry.find(structureDefinitionId()).orElse(null);
        long now = level.getGameTime();
        if (definition == null) {
            structureDirty = false;
            lastValidation = null;
            nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
            changeState(StructureState.UNFORMED, null);
            return;
        }

        // A formed structure whose footprint is not fully loaded is PENDING, not permanently invalid.
        if (structureState == StructureState.FORMED
                && !definition.bounds(worldPosition, facing).isLoaded(level)) {
            structureDirty = false;
            lastValidation = null;
            nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
            changeState(StructureState.PENDING, null);
            return;
        }

        if (!structureDirty && (structureState == StructureState.FORMED || now < nextRetryGameTime)) return;
        structureDirty = false;
        MultiblockValidation validation = MultiblockValidator.validate(level, worldPosition, facing, definition);
        validationCount++;
        lastValidation = validation;
        switch (validation.status()) {
            case FORMED -> changeState(StructureState.FORMED, validation);
            case INVALID -> {
                nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
                changeState(StructureState.UNFORMED, validation);
            }
            case NOT_LOADED -> {
                nextRetryGameTime = now + RETRY_INTERVAL_TICKS;
                changeState(StructureState.PENDING, validation);
            }
        }
    }

    /** Called only when the lifecycle state actually changes; never destructive on PENDING. */
    protected void onStructureStateChanged(StructureState previous, StructureState current,
                                           @Nullable MultiblockValidation validation) {}

    final boolean isBlockPotentiallyRelevant(BlockPos pos) {
        if (level == null || pos.equals(worldPosition)) return false;
        MultiblockDefinition definition = MultiblockRegistry.find(structureDefinitionId()).orElse(null);
        if (definition == null) return false;
        return definition.bounds(worldPosition, facingOrDefault()).contains(pos);
    }

    private Direction facingOrDefault() {
        Direction facing = structureFacing();
        return facing == null ? Direction.NORTH : facing;
    }

    private void changeState(StructureState next, @Nullable MultiblockValidation validation) {
        StructureState previous = structureState;
        if (previous == next) return;
        structureState = next;
        onStructureStateChanged(previous, next, validation);
    }

    private void resetStructureState() {
        structureDirty = true;
        nextRetryGameTime = 0L;
        lastFacing = null;
        lastValidation = null;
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
