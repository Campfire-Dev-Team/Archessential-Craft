package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlock;
import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlockEntity;
import io.github.SanWhite0.archessential.multiblock.MultiblockMatch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.ItemStackHandler;

/** Internal reference controller whose only extra state is the tier-change counter used by tests. */
public final class MultiblockTestTierControllerEntity extends MultiblockControllerBlockEntity {
    private int tierChanges;
    private final ItemStackHandler inventory = new ItemStackHandler(1);

    public MultiblockTestTierControllerEntity(BlockPos pos, BlockState state) {
        super(MultiblockTestContent.TIER_CONTROLLER_ENTITY.get(), pos, state);
        capabilities().register(ForgeCapabilities.ITEM_HANDLER, () -> inventory);
    }

    @Override
    protected ResourceLocation structureFamilyId() {
        return MultiblockTestContent.TIER_FAMILY_ID;
    }

    @Override
    protected Direction structureFacing() {
        return getBlockState().getValue(MultiblockControllerBlock.FACING);
    }

    @Override
    protected void onTierChanged(int previousTier, int currentTier, MultiblockMatch match) {
        tierChanges++;
    }

    public int tierChanges() {
        return tierChanges;
    }
}
