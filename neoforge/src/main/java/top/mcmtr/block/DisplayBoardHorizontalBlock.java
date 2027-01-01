package top.mcmtr.block;

import java.util.EnumMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.block.IBlock;
import top.mcmtr.item.ModelBlockItem;

public class DisplayBoardHorizontalBlock extends Block {

	public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
	public static final IntegerProperty TYPE = IntegerProperty.create("type", 0, 5);

	public DisplayBoardHorizontalBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TYPE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, TYPE);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection())
				.setValue(TYPE, ModelBlockItem.selectedModel(context.getItemInHand(), 0));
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
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return boardShape(state.getValue(FACING), false);
	}

	private static final EnumMap<Direction, VoxelShape> HORIZONTAL = createShapes(false);
	private static final EnumMap<Direction, VoxelShape> VERTICAL = createShapes(true);

	static VoxelShape boardShape(Direction facing, boolean vertical) {
		return (vertical ? VERTICAL : HORIZONTAL).get(facing);
	}

	private static EnumMap<Direction, VoxelShape> createShapes(boolean vertical) {
		final var shapes = new EnumMap<Direction, VoxelShape>(Direction.class);
		final double left = vertical ? 0.5 : -4.5;
		final double right = vertical ? 15.5 : 21.1;
		final double top = vertical ? 27.2 : 21.1;
		for (Direction facing : Direction.Plane.HORIZONTAL) {
			// The two easels share the same support. Follow the 22.5 degree slope in short bands.
			VoxelShape shape = Shapes.or(
					IBlock.getVoxelShapeByDirection(3, 0, 4, 13, 8, 12.6, facing),
					IBlock.getVoxelShapeByDirection(0, 7, 9.5, 16, 7.8, 11, facing),
					IBlock.getVoxelShapeByDirection(7.5, 8, 4, 8.5, 20, 5, facing),
					IBlock.getVoxelShapeByDirection(3, 25.4, 0, 13, 27.9, 2, facing));
			for (double y = 7.7; y < 25.4; y += 4) {
				double end = Math.min(y + 4, 25.4);
				double front = 11.5 - 0.4142 * end;
				double back = 12.6 - 0.4142 * y;
				shape = Shapes.or(shape,
						IBlock.getVoxelShapeByDirection(3, y, front, 4, end, back, facing),
						IBlock.getVoxelShapeByDirection(12, y, front, 13, end, back, facing));
			}
			for (double y = 7.7; y < top; y += 4) {
				double end = Math.min(y + 4, top);
				shape = Shapes.or(shape, IBlock.getVoxelShapeByDirection(left, y, 13.45 - 0.4142 * end,
						right, end, 13.57 - 0.4142 * y, facing));
			}
			shapes.put(facing, shape);
		}
		return shapes;
	}
}
