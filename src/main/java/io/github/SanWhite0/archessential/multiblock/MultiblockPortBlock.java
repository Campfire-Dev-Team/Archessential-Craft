package io.github.SanWhite0.archessential.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * A stateless port block: it only declares which capability it proxies. All storage and behaviour
 * live in the controller; the companion {@link MultiblockPortBlockEntity} only records the controller
 * position. Register one block/block-entity type per port kind or machine as needed.
 */
public class MultiblockPortBlock extends Block implements EntityBlock {
    private final MultiblockPortKind<?> kind;
    private final Supplier<? extends BlockEntityType<? extends MultiblockPortBlockEntity>> entityType;

    /**
     * @param kind       capability proxied by this port
     * @param entityType deferred block-entity type (resolved only when a port entity is created)
     */
    public MultiblockPortBlock(MultiblockPortKind<?> kind,
                               Supplier<? extends BlockEntityType<? extends MultiblockPortBlockEntity>> entityType,
                               Properties properties) {
        super(properties);
        this.kind = Objects.requireNonNull(kind, "kind");
        this.entityType = Objects.requireNonNull(entityType, "entityType");
    }

    public MultiblockPortKind<?> kind() {
        return kind;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MultiblockPortBlockEntity(entityType.get(), pos, state);
    }
}
