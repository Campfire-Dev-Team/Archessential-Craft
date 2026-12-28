package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Port proxy: stores only the controller position (and nothing else persistent). Capability queries
 * are forwarded to the formed controller; the returned views are cached here only so that removing the
 * port, unbinding it, or a controller state/capability invalidation invalidates every handed-out
 * LazyOptional. No inventory, fluid or energy is ever stored in a port.
 */
public class MultiblockPortBlockEntity extends BlockEntity {
    private static final String CONTROLLER_POS_TAG = "ControllerPos";

    @Nullable private BlockPos controllerPos;
    private final Map<Query, LazyOptional<?>> cached = new LinkedHashMap<>();
    private boolean removed;

    public MultiblockPortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Nullable
    public MultiblockPortKind<?> kind() {
        return getBlockState().getBlock() instanceof MultiblockPortBlock port ? port.kind() : null;
    }

    /** Position of the controller this port is currently bound to, or null when unbound. */
    @Nullable
    public BlockPos controllerPos() {
        return controllerPos;
    }

    /** Binds the port to a controller; returns false when it was already bound to that controller. */
    public boolean bind(BlockPos controller) {
        Objects.requireNonNull(controller, "controller");
        if (controller.equals(controllerPos)) return false;
        controllerPos = controller.immutable();
        invalidateCapabilities();
        setChanged();
        return true;
    }

    /** Clears the binding if it points at this controller; returns whether anything changed. */
    public boolean unbind(BlockPos controller) {
        if (!Objects.equals(controllerPos, controller)) return false;
        controllerPos = null;
        invalidateCapabilities();
        setChanged();
        return true;
    }

    @Nullable
    public MultiblockControllerBlockEntity controller() {
        if (removed || controllerPos == null || level == null) return null;
        if (!level.hasChunkAt(controllerPos)) return null;
        return level.getBlockEntity(controllerPos) instanceof MultiblockControllerBlockEntity controller
                && controller.isFormed() ? controller : null;
    }

    @SuppressWarnings("unchecked")
    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        MultiblockPortKind<?> kind = kind();
        if (kind == null || !kind.matches(capability)) return LazyOptional.empty();
        Query query = new Query(capability, side);
        LazyOptional<?> existing = cached.get(query);
        if (existing != null && existing.isPresent()) return (LazyOptional<T>) existing;
        MultiblockControllerBlockEntity controller = controller();
        if (controller == null) return LazyOptional.empty();
        T value = controller.resolvePortCapability(capability, side, this);
        if (value == null) return LazyOptional.empty();
        LazyOptional<T> created = LazyOptional.of(() -> value);
        cached.put(query, created);
        return created;
    }

    /** Invalidates every view this port has handed out; called on unbind/removal/controller invalidation. */
    public void invalidateCapabilities() {
        for (LazyOptional<?> optional : cached.values()) optional.invalidate();
        cached.clear();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        invalidateCapabilities();
    }

    @Override
    public void onChunkUnloaded() {
        invalidateCapabilities();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        removed = true;
        invalidateCapabilities();
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (controllerPos != null) tag.putLong(CONTROLLER_POS_TAG, controllerPos.asLong());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        controllerPos = tag.contains(CONTROLLER_POS_TAG, 4) ? BlockPos.of(tag.getLong(CONTROLLER_POS_TAG)) : null;
        invalidateCapabilities();
    }

    private record Query(Capability<?> capability, @Nullable Direction side) {}
}
