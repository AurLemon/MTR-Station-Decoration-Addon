package top.mcmtr.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import top.mcmtr.registry.MSDBlockEntities;

public final class NewCatenaryNodeBlock extends OldNodeBlock {

	public NewCatenaryNodeBlock(Properties properties) {
		super(properties, MSDBlockEntities.NEW_CATENARY_NODE);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		// The modern node is directionless. Only the legacy rack models use FACING.
		builder.add(IS_CONNECTED);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(IS_CONNECTED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}
}
