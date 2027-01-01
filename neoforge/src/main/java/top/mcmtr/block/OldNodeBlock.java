package top.mcmtr.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.mtr.block.IBlock;
import org.mtr.registry.RegistryServer;
import top.mcmtr.init.MSDNeoForgeRuntime;
import top.mcmtr.packet.MSDPacketOpenCatenaryScreen;
import top.mcmtr.registry.MSDBlocks;

public class OldNodeBlock extends Block implements EntityBlock, CatenaryNode {

	public static final DirectionProperty FACING = BlockStateProperties.FACING;

	private final java.util.function.Supplier<BlockEntityType<OldNodeBlockEntity>> blockEntityType;

	public OldNodeBlock(BlockBehaviour.Properties properties, java.util.function.Supplier<BlockEntityType<OldNodeBlockEntity>> blockEntityType) {
		super(properties);
		this.blockEntityType = blockEntityType;
		BlockState initial = defaultBlockState().setValue(IS_CONNECTED, false);
		registerDefaultState(initial.hasProperty(FACING) ? initial.setValue(FACING, Direction.NORTH) : initial);
	}

	@Override
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		if (!(this instanceof NewCatenaryNodeBlock)) {
			tooltip.add(Component.translatable("tooltip.msd.deprecated").withStyle(ChatFormatting.RED));
		}
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, IS_CONNECTED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = defaultBlockState();
		return state.hasProperty(FACING) ? state.setValue(FACING, context.getHorizontalDirection()) : state;
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		if (!state.hasProperty(FACING)) return state;
		final Direction facing = state.getValue(FACING);
		return facing.getAxis().isVertical() ? state : state.setValue(FACING, rotation.rotate(facing));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		if (!state.hasProperty(FACING)) return state;
		final Direction facing = state.getValue(FACING);
		return facing.getAxis().isVertical() ? state : state.rotate(mirror.getRotation(facing));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new OldNodeBlockEntity(blockEntityType.get(), pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		return openScreenWithBrush(state, level, pos, player);
	}

	@Override
	protected ItemInteractionResult useItemOn(
			ItemStack stack,
			BlockState state,
			Level level,
			BlockPos pos,
			Player player,
			InteractionHand hand,
			BlockHitResult hitResult) {
		final InteractionResult result = openScreenWithBrush(state, level, pos, player);
		return result.consumesAction() ? ItemInteractionResult.SUCCESS : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
	}

	@Override
	protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
		if (!(state.is(MSDBlocks.TRANS_CATENARY_NODE.get()) && newState.is(MSDBlocks.NEW_CATENARY_NODE.get()))) {
			CatenaryNode.onReplaced(state, level, pos, newState);
		}
		super.onRemove(state, level, pos, newState, movedByPiston);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.is(MSDBlocks.TRANS_CATENARY_NODE.get()) && state.getValue(IS_CONNECTED)
				? RenderShape.INVISIBLE : super.getRenderShape(state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.block();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	private InteractionResult openScreenWithBrush(BlockState state, Level level, BlockPos pos, Player player) {
		if (!state.is(MSDBlocks.NEW_CATENARY_NODE.get()) && !state.is(MSDBlocks.TRANS_CATENARY_NODE.get())) {
			return InteractionResult.PASS;
		}
		return IBlock.checkHoldingBrush(level, player, () -> {
			if (player instanceof ServerPlayer serverPlayer) {
				if (state.is(MSDBlocks.TRANS_CATENARY_NODE.get())) {
					if (!MSDNeoForgeRuntime.canEdit(serverPlayer, pos)) {
						return;
					}
					// In-place upgrade: retain the legacy line IDs, connection flag and endpoint offset.
					if (level.getBlockEntity(pos) instanceof OldNodeBlockEntity original
							&& level.setBlock(pos, MSDBlocks.NEW_CATENARY_NODE.get().defaultBlockState()
									.setValue(IS_CONNECTED, state.getValue(IS_CONNECTED)), Block.UPDATE_ALL)
							&& level.getBlockEntity(pos) instanceof OldNodeBlockEntity replacement) {
						replacement.setOffsetPosition(original.getOffsetX(), original.getOffsetY(), original.getOffsetZ());
					}
				} else {
					RegistryServer.sendPacketToClient(serverPlayer, new MSDPacketOpenCatenaryScreen(pos, state.getValue(IS_CONNECTED)));
				}
			}
		});
	}

	public static class OldNodeBlockEntity extends BlockEntity implements CatenaryNode.Endpoint {

		private static final String KEY_OFFSET_POSITION = "msd_offset_position_";
		private double offsetX;
		private double offsetY;
		private double offsetZ;

		public OldNodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
			super(type, pos, state);
		}

		public void setOffsetPosition(double offsetX, double offsetY, double offsetZ) {
			this.offsetX = offsetX;
			this.offsetY = offsetY;
			this.offsetZ = offsetZ;
			setChanged();
			if (level != null) {
				level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
			}
		}

		public double getOffsetX() {
			return offsetX;
		}

		public double getOffsetY() {
			return offsetY;
		}

		public double getOffsetZ() {
			return offsetZ;
		}

		@Override
		public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
			return saveWithoutMetadata(registries);
		}

		@Override
		public ClientboundBlockEntityDataPacket getUpdatePacket() {
			return ClientboundBlockEntityDataPacket.create(this);
		}

		@Override
		protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
			super.saveAdditional(tag, registries);
			tag.putDouble(KEY_OFFSET_POSITION + "x", offsetX);
			tag.putDouble(KEY_OFFSET_POSITION + "y", offsetY);
			tag.putDouble(KEY_OFFSET_POSITION + "z", offsetZ);
		}

		@Override
		protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries) {
			super.loadAdditional(tag, registries);
			offsetX = tag.getDouble(KEY_OFFSET_POSITION + "x");
			offsetY = tag.getDouble(KEY_OFFSET_POSITION + "y");
			offsetZ = tag.getDouble(KEY_OFFSET_POSITION + "z");
		}
	}
}
