package io.github.SanWhite0.archessential.multiblock.test;

import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlock;
import io.github.SanWhite0.archessential.multiblock.MultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** Internal three-cell line controller used to test overlapping structure ownership. */
public final class MultiblockTestLineControllerEntity extends MultiblockControllerBlockEntity {
    public MultiblockTestLineControllerEntity(BlockPos pos, BlockState state) {
        super(MultiblockTestContent.LINE_CONTROLLER_ENTITY.get(), pos, state);
    }

    @Override
    protected ResourceLocation structureDefinitionId() {
        return MultiblockTestContent.LINE_DEFINITION_ID;
    }

    @Override
    protected Direction structureFacing() {
        return getBlockState().getValue(MultiblockControllerBlock.FACING);
    }
}
