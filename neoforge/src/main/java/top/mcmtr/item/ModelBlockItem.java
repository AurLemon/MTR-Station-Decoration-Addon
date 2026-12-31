package top.mcmtr.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class ModelBlockItem extends BlockItem {

	private static final String HOLD = "hold_num";
	private final int modelCount;

	public ModelBlockItem(Block block, int modelCount) {
		// Preserve existing Oxygen stacks. The selected model belongs to the whole stack.
		super(block, new Properties());
		this.modelCount = modelCount;
	}

	public int getModelCount() {
		return modelCount;
	}

	public static int selectedModel(ItemStack stack, int fallback) {
		if (!(stack.getItem() instanceof ModelBlockItem item)) {
			return fallback;
		}
		final int selected = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(HOLD);
		return selected >= 0 && selected < item.modelCount ? selected : 0;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		final ItemStack stack = player.getItemInHand(hand);
		if (modelCount <= 1) {
			return InteractionResultHolder.pass(stack);
		}
		if (!level.isClientSide) {
			final int next = (selectedModel(stack, 0) + 1) % modelCount;
			final CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
			if (next == 0) {
				tag.remove(HOLD);
			} else {
				tag.putInt(HOLD, next);
			}
			if (tag.isEmpty()) {
				stack.remove(DataComponents.CUSTOM_DATA);
			} else {
				stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
			}
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, tooltip, flag);
		tooltip.add(Component.translatable("tooltip.msd.model_count", modelCount).withStyle(ChatFormatting.GOLD));
	}
}
