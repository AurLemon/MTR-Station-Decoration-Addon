package top.mcmtr.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import top.mcmtr.block.CatenaryNode;
import top.mcmtr.block.RigidCatenaryNodeBlock;

abstract class CatenaryTool extends Item {

	private static final String POS = "catenary_pos";
	private static final String DIMENSION = "catenary_dimension";
	private final boolean rigid;

	CatenaryTool(Properties properties, boolean rigid) {
		super(properties.stacksTo(1));
		this.rigid = rigid;
	}

	private boolean accepts(BlockState state) {
		return state.getBlock() instanceof CatenaryNode && (state.getBlock() instanceof RigidCatenaryNodeBlock) == rigid;
	}

	@Override
	public final InteractionResult useOn(UseOnContext context) {
		final BlockPos clicked = context.getClickedPos();
		final BlockState state = context.getLevel().getBlockState(clicked);
		if (!accepts(state)) {
			return InteractionResult.FAIL;
		}
		if (!(context.getLevel() instanceof ServerLevel level) || !(context.getPlayer() instanceof ServerPlayer player)) {
			return InteractionResult.SUCCESS;
		}

		if (!player.mayBuild() || !level.mayInteract(player, clicked)) {
			return InteractionResult.FAIL;
		}

		final var stack = context.getItemInHand();
		final var selected = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		final String dimension = level.dimension().location().toString();
		if (!selected.contains(POS) || !dimension.equals(selected.getString(DIMENSION))) {
			CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
				tag.putLong(POS, clicked.asLong());
				tag.putString(DIMENSION, dimension);
			});
			return InteractionResult.SUCCESS;
		}

		final BlockPos first = BlockPos.of(selected.getLong(POS));
		CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
			tag.remove(POS);
			tag.remove(DIMENSION);
		});
		if (first.equals(clicked)) {
			return InteractionResult.SUCCESS;
		}
		if (!level.hasChunkAt(first) || !level.mayInteract(player, first) || !level.mayInteract(player, clicked) || !player.mayBuild()) {
			return InteractionResult.FAIL;
		}
		final BlockState firstState = level.getBlockState(first);
		return accepts(firstState) ? finish(level, first, clicked, firstState, state) : InteractionResult.FAIL;
	}

	protected abstract InteractionResult finish(ServerLevel level, BlockPos first, BlockPos second, BlockState firstState, BlockState secondState);
}
