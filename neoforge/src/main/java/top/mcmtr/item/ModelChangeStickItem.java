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
		final BlockState state = level.getBlockState(context.getClickedPos());
		if (!(state.getBlock().asItem() instanceof ModelBlockItem item)
				|| !(state.getBlock().getStateDefinition().getProperty("type") instanceof IntegerProperty type)) {
			return InteractionResult.PASS;
		}
		if (!level.isClientSide) {
			final int next = (state.getValue(type) + 1) % item.getModelCount();
			level.setBlock(context.getClickedPos(), state.setValue(type, next), Block.UPDATE_ALL);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("tooltip.msd.can_change_model").withStyle(ChatFormatting.GOLD));
	}
}
