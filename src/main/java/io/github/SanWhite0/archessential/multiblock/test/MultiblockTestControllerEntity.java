package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlockEntity;
import io.github.SanWhite0.archessential.multiblock.MultiblockMatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.ItemStackHandler;

import java.util.List;

/** Minimal health-agnostic reference controller; the one-slot handler demonstrates cap gating. */
public final class MultiblockTestControllerEntity extends MultiblockControllerBlockEntity {
    private final ItemStackHandler inventory = new ItemStackHandler(1);
    private int moduleChanges;

    public MultiblockTestControllerEntity(BlockPos pos, BlockState state) {
        super(MultiblockTestContent.CONTROLLER_ENTITY.get(), pos, state);
        capabilities().register(ForgeCapabilities.ITEM_HANDLER, () -> inventory);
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
    protected void onMatchedModulesChanged(List<MultiblockMatch.MatchedModule> previousModules,
                                           List<MultiblockMatch.MatchedModule> currentModules,
                                           MultiblockMatch match) {
        moduleChanges++;
    }

    public int moduleChanges() {
        return moduleChanges;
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
