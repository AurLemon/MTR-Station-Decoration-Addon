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
import top.mcmtr.block.RailingStairBlock;

public final class ModelBlockItem extends BlockItem {

	private static final String HOLD = "hold_num";
	private final int modelCount;

	public ModelBlockItem(Block block, int modelCount) {
		super(block, new Properties().stacksTo(1));
		this.modelCount = modelCount;
	}

	@Override
	public int getMaxStackSize(ItemStack stack) {
		// An old Oxygen stack may contain multiple pieces. Accept its count without allowing more.
		return Math.max(stack.getCount(), stack.getOrDefault(DataComponents.MAX_STACK_SIZE, 1));
	}

	public int getModelCount() {
		// Upstream ItemHold offers six railing previews, but the installed railing has five stick steps.
		return getBlock() instanceof RailingStairBlock ? 5 : modelCount;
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
		if (!level.isClientSide) {
			final CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
			// ItemHold distinguishes a never-used stack from one explicitly switched to zero.
			final int next = tag.contains(HOLD) ? (selectedModel(stack, 0) + 1) % modelCount : 0;
			tag.putInt(HOLD, next);
			stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		super.appendHoverText(stack, context, tooltip, flag);
		tooltip.add(Component.translatable("tooltip.msd.model_count", getModelCount()).withStyle(ChatFormatting.GOLD));
	}
}
