package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Internal controller for the three-cell line used by the overlap/ownership GameTest. */
public final class MultiblockTestLineControllerBlock extends MultiblockControllerBlock {
    public MultiblockTestLineControllerBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockTestLineControllerEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, MultiblockTestContent.LINE_CONTROLLER_ENTITY.get(),
                (lvl, pos, st, entity) -> entity.tickStructure());
    }
}
