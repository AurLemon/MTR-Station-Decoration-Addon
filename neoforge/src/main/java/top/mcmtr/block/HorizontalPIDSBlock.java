package top.mcmtr.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.mtr.block.BlockPIDSHorizontalBase;

abstract class HorizontalPIDSBlock extends BlockPIDSHorizontalBase {

	protected HorizontalPIDSBlock(BlockBehaviour.Properties properties, int maxArrivals) {
		super(properties, maxArrivals);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos other = context.getClickedPos().relative(context.getHorizontalDirection().getOpposite());
		return MultiblockPlacement.canPlace(context, other) ? super.getStateForPlacement(context) : null;
	}

	@Override
	protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		if (direction == state.getValue(BlockStateProperties.HORIZONTAL_FACING)
				&& (!neighbor.is(this) || neighbor.getValue(BlockStateProperties.HORIZONTAL_FACING) != direction.getOpposite())) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
	}

	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		// MTR clears the expected drop owner in creative, even when a half is missing.
		if (!level.isClientSide && player.isCreative()) {
			Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
			BlockState other = level.getBlockState(pos.relative(facing));
			if (!other.is(this) || other.getValue(BlockStateProperties.HORIZONTAL_FACING) != facing.getOpposite()) {
				return state;
			}
		}
		return super.playerWillDestroy(level, pos, state, player);
	}
}
