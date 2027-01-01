package top.mcmtr.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class ModelChangeStickItem extends Item {

	public ModelChangeStickItem() {
		super(new Properties().stacksTo(1));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		final Level level = context.getLevel();
		final var player = context.getPlayer();
		if (player == null || !player.mayBuild() || !level.mayInteract(player, context.getClickedPos())) {
			return InteractionResult.FAIL;
		}
		final BlockState state = level.getBlockState(context.getClickedPos());
		if (!(state.getBlock().asItem() instanceof ModelBlockItem item)
				|| !(state.getBlock().getStateDefinition().getProperty("type") instanceof IntegerProperty type)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide) {
			// Type 5 is placeable from the railing item even though the stick cycles 0..4.
			final int current = state.getValue(type);
			final int next = current >= item.getModelCount() - 1 ? 0 : current + 1;
			level.setBlock(context.getClickedPos(), state.setValue(type, next), Block.UPDATE_ALL);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.msd.can_change_model").withStyle(ChatFormatting.GOLD));
	}
}
