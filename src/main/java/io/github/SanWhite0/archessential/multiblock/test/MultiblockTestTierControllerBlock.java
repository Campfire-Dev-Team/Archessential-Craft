package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Internal reference controller for the tier-family GameTest. Not in the creative tab. */
public final class MultiblockTestTierControllerBlock extends MultiblockControllerBlock {
    public MultiblockTestTierControllerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockTestTierControllerEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, MultiblockTestContent.TIER_CONTROLLER_ENTITY.get(),
                (lvl, pos, st, entity) -> entity.tickStructure());
    }
}
