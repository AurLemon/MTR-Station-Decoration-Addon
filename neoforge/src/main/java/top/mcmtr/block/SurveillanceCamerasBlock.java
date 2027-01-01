package top.mcmtr.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.block.IBlock;

public class SurveillanceCamerasBlock extends AbstractChangeModelBlock {

	public static final IntegerProperty TYPE = IntegerProperty.create("type", 0, 5);

	private final boolean wallVariant;

	public SurveillanceCamerasBlock(BlockBehaviour.Properties properties, boolean wallVariant) {
		super(properties);
		this.wallVariant = wallVariant;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		final Direction facing = state.getValue(FACING);
		// The legacy wall ID reverses types 0 and 1. Higher types always use the wall model.
		final int type = state.getValue(TYPE);
		if (wallVariant ? type != 1 : type != 0) {
			return Shapes.or(
					IBlock.getVoxelShapeByDirection(6.5, 6.5, 0, 9.5, 9.5, 1, facing),
					IBlock.getVoxelShapeByDirection(7.5, 7.5, 1, 8.5, 8.5, 4, facing),
					IBlock.getVoxelShapeByDirection(6.5, 7.2, 2.49, 9.5, 12.28, 9.2, facing),
					IBlock.getVoxelShapeByDirection(6.5, 8.28, 8.8, 9.5, 10, 11.04, facing));
		}
		return Shapes.or(
				box(6.5, 15, 6.5, 9.5, 16, 9.5),
				box(7.5, 13, 7.5, 8.5, 15, 8.5),
				IBlock.getVoxelShapeByDirection(6.5, 9.04, 4.77, 9.5, 14.12, 11.47, facing),
				IBlock.getVoxelShapeByDirection(6.5, 10.12, 11.08, 9.5, 11.82, 13.32, facing));
	}

	@Override
	protected Property<Integer> getTypeProperty() {
		return TYPE;
	}
}
