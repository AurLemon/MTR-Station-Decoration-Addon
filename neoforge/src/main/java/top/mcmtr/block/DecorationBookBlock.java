package top.mcmtr.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.block.IBlock;

public class DecorationBookBlock extends AbstractChangeModelBlock {

	public static final IntegerProperty TYPE = IntegerProperty.create("type", 0, 5);

	public DecorationBookBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (state.getValue(TYPE) == 0) {
			return IBlock.getVoxelShapeByDirection(0.7, 0, 1.7, 15.25, 0.5, 14.65, state.getValue(FACING));
		}
		return Shapes.or(
				IBlock.getVoxelShapeByDirection(2.55, 0, -0.46, 15.5, 0.5, 14.1, state.getValue(FACING)),
				IBlock.getVoxelShapeByDirection(10.95, 0.2, 4, 16, 11.5, 13, state.getValue(FACING)));
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected Property<Integer> getTypeProperty() {
		return TYPE;
	}
}
