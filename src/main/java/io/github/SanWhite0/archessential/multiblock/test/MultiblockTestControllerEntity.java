package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlockEntity;
import io.github.SanWhite0.archessential.multiblock.MultiblockMatch;
import io.github.SanWhite0.archessential.multiblock.MultiblockValidation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Minimal health-agnostic reference controller; the one-slot handler demonstrates cap gating. */
public final class MultiblockTestControllerEntity extends MultiblockControllerBlockEntity {
    private final ItemStackHandler inventory = new ItemStackHandler(1);
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> inventory);
    private int moduleChanges;

    public MultiblockTestControllerEntity(BlockPos pos, BlockState state) {
        super(MultiblockTestContent.CONTROLLER_ENTITY.get(), pos, state);
    }

    @Override
    protected ResourceLocation structureDefinitionId() {
        return MultiblockTestContent.DEFINITION_ID;
    }

    @Override
    protected Direction structureFacing() {
        return getBlockState().getValue(MultiblockTestControllerBlock.FACING);
    }

    @Override
    protected void onStructureStateChanged(StructureState previous, StructureState current,
                                           @Nullable MultiblockValidation validation) {
        // Old LazyOptional references are deliberately invalidated on every transition.
        itemHandler.invalidate();
        if (current == StructureState.FORMED) itemHandler = LazyOptional.of(() -> inventory);
    }

    @Override
    protected void onMatchedModulesChanged(List<MultiblockMatch.MatchedModule> previousModules,
                                           List<MultiblockMatch.MatchedModule> currentModules,
                                           MultiblockMatch match) {
        moduleChanges++;
    }

    public int moduleChanges() {
        return moduleChanges;
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER)
            return isFormed() ? itemHandler.cast() : LazyOptional.empty();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> inventory);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("TestInventory", inventory.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("TestInventory", 10)) inventory.deserializeNBT(tag.getCompound("TestInventory"));
    }
}
