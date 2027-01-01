package top.mcmtr.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.block.BlockDirectionalDoubleBlockBase;
import org.mtr.block.IBlock;
import org.mtr.data.TicketSystem;
import org.mtr.packet.PacketOpenTicketMachineScreen;
import org.mtr.registry.RegistryServer;

public class YuuniTicketBlock extends BlockDirectionalDoubleBlockBase {

	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

	public YuuniTicketBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(HALF, IBlock.DoubleBlockHalf.LOWER));
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
		builder.add(FACING, HALF);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		if (!MultiblockPlacement.canPlace(context, context.getClickedPos().above())) return null;
		final BlockState state = super.getStateForPlacement(context);
		return state == null ? null : state.setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		Direction partner = state.getValue(HALF) == IBlock.DoubleBlockHalf.UPPER ? Direction.DOWN : Direction.UP;
		if (direction == partner && (!neighbor.is(this) || neighbor.getValue(HALF) == state.getValue(HALF)
				|| neighbor.getValue(FACING) != state.getValue(FACING))) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == IBlock.DoubleBlockHalf.UPPER) {
			BlockState lower = level.getBlockState(pos.below());
			if (!lower.is(this) || lower.getValue(HALF) != IBlock.DoubleBlockHalf.LOWER || lower.getValue(FACING) != state.getValue(FACING)) {
				return state;
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
			RegistryServer.sendPacketToClient(serverPlayer, new PacketOpenTicketMachineScreen(TicketSystem.getBalance(level, player)));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		final Direction facing = state.getValue(FACING);
		final int height = state.getValue(HALF) == IBlock.DoubleBlockHalf.UPPER ? 15 : 16;
		return IBlock.getVoxelShapeByDirection(0, 0, 2, 16, height, 14, facing);
	}

	@Override
	protected BlockState getAdditionalState(BlockPos pos, Direction facing) {
		return defaultBlockState().setValue(FACING, facing).setValue(HALF, IBlock.DoubleBlockHalf.UPPER);
	}
}
