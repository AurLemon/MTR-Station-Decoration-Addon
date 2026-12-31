package top.mcmtr.block;

import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import top.mcmtr.registry.MSDBlockEntities;

public final class NewCatenaryNodeBlock extends OldNodeBlock {

	public NewCatenaryNodeBlock(Properties properties) {
		super(properties, MSDBlockEntities.NEW_CATENARY_NODE);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(IS_CONNECTED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}
}
