package io.github.SanWhite0.archessential.alchemy;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;

public final class AlchemyMachineBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    public final MachineKind kind;
    public AlchemyMachineBlock(MachineKind kind, Properties properties) {
        super(properties); this.kind = kind; registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(FILLED, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(ACTIVE, FILLED); }
    @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        if (kind != MachineKind.CRUCIBLE) return super.getShape(state,level,pos,context);
        return net.minecraft.world.phys.shapes.Shapes.or(box(2,2,2,14,4,14),box(1,4,1,3,13,15),
                box(13,4,1,15,13,15),box(3,4,1,13,13,3),box(3,4,13,13,13,15));
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public void animateTick(BlockState state,Level level,BlockPos pos,net.minecraft.util.RandomSource random) {
        if(kind==MachineKind.CRUCIBLE&&state.getValue(ACTIVE)&&random.nextInt(3)==0)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.ENTITY_EFFECT,pos.getX()+.3+random.nextDouble()*.4,pos.getY()+.65,pos.getZ()+.3+random.nextDouble()*.4,.5,.4,.65);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AlchemyMachineEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, AlchemyContent.ENTITY.get(), AlchemyMachineEntity::tick);
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof AlchemyMachineEntity entity) {
            if (!AlchemyResearch.open(server, kind)) return InteractionResult.CONSUME;
            entity.licensed = true;
            if (kind == MachineKind.CRUCIBLE) return entity.useCrucible(server, hand);
            if (player.isShiftKeyDown() && entity.charge(server)) return InteractionResult.CONSUME;
            NetworkHooks.openScreen(server, entity, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof AlchemyMachineEntity machine ? machine.comparator() : 0;
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level.getBlockEntity(pos) instanceof AlchemyMachineEntity entity) {
            entity.dropContents();
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
