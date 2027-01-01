package top.mcmtr.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.block.IBlock;

public class RailingStairBlock extends AbstractChangeModelBlock {

	public static final IntegerProperty TYPE = IntegerProperty.create("type", 0, 5);

	private final boolean mirror;
	private final int defaultType;

	public RailingStairBlock(BlockBehaviour.Properties properties, boolean mirror, int defaultType) {
		super(properties);
		this.mirror = mirror;
		this.defaultType = defaultType;
		registerDefaultState(defaultBlockState().setValue(TYPE, defaultType));
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		if (mirror) {
			tooltip.add(Component.translatable("tooltip.msd.mirror").withStyle(ChatFormatting.GOLD));
		}
		if (defaultType == 0) return;
		final boolean glass = getDescriptionId().contains("_glass");
		tooltip.add(Component.translatable(glass ? "tooltip.msd.metal_glass" : "tooltip.msd.metal_iron").withStyle(ChatFormatting.GRAY));
		final String part = switch (defaultType) {
			case 1 -> "start";
			case 2 -> "middle";
			case 3 -> "end";
			case 4 -> "corner_1";
			default -> "corner_2";
		};
		tooltip.add(Component.translatable("tooltip.msd.part_" + part).withStyle(ChatFormatting.GRAY));
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		final int index = defaultType == 0 ? state.getValue(TYPE) : defaultType;
		if (index == 4) {
			return mirror
					? IBlock.getVoxelShapeByDirection(13, 0, 0, 16, 24, 3, state.getValue(FACING))
					: IBlock.getVoxelShapeByDirection(0, 0, 0, 3, 24, 3, state.getValue(FACING));
		}
		if (index == 5) {
			final VoxelShape shape1;
			final VoxelShape shape2;
			if (mirror) {
				shape1 = IBlock.getVoxelShapeByDirection(1, 0, 1, 16, 24, 3, state.getValue(FACING));
				shape2 = IBlock.getVoxelShapeByDirection(1, 0, 1, 3, 24, 16, state.getValue(FACING));
			} else {
				shape1 = IBlock.getVoxelShapeByDirection(0, 0, 1, 15, 24, 3, state.getValue(FACING));
				shape2 = IBlock.getVoxelShapeByDirection(13, 0, 1, 15, 24, 16, state.getValue(FACING));
			}
			return Shapes.or(shape1, shape2);
		}
		return IBlock.getVoxelShapeByDirection(0, 0, 1, 16, 24, 3, state.getValue(FACING));
	}

	@Override
	protected int defaultTypeValue() {
		return defaultType;
	}

	@Override
	protected Property<Integer> getTypeProperty() {
		return TYPE;
	}
}
