package top.mcmtr.item;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.core.data.Position;
import org.mtr.core.data.TwoPositionsBase;
import top.mcmtr.block.CatenaryNode;
import top.mcmtr.core.data.Catenary;
import top.mcmtr.core.data.CatenaryType;
import top.mcmtr.core.data.OffsetPosition;
import top.mcmtr.core.operation.MSDDeleteDataRequest;
import top.mcmtr.core.operation.MSDUpdateDataRequest;
import top.mcmtr.init.MSDNeoForgeRuntime;

public final class CatenaryConnectorItem extends CatenaryTool {

	private final boolean isConnector;
	private final CatenaryType catenaryType;

	public CatenaryConnectorItem(Properties properties, boolean isConnector, CatenaryType catenaryType) {
		super(properties, false);
		this.isConnector = isConnector;
		this.catenaryType = catenaryType;
	}

	@Override
	protected InteractionResult finish(ServerLevel level, BlockPos first, BlockPos second, BlockState firstState, BlockState secondState) {
		return isConnector ? connect(level, first, second, firstState, secondState, catenaryType)
				: remove(level, first, second, firstState, secondState);
	}

	public static InteractionResult connect(ServerLevel level, BlockPos firstPos, BlockPos secondPos, BlockState firstState, BlockState secondState, CatenaryType catenaryType) {
		if (!(level.getBlockEntity(firstPos) instanceof CatenaryNode.Endpoint firstBlockEntity)
				|| !(level.getBlockEntity(secondPos) instanceof CatenaryNode.Endpoint secondBlockEntity)
				|| catenaryType == CatenaryType.NONE || catenaryType == CatenaryType.RIGID_CATENARY) {
			return InteractionResult.FAIL;
		}

		final Position startPosition = toPosition(firstPos);
		final Position endPosition = toPosition(secondPos);
		final OffsetPosition startOffset = firstBlockEntity.offset();
		final OffsetPosition endOffset = secondBlockEntity.offset();
		if (!Catenary.verifyPosition(startPosition, endPosition, startOffset, endOffset)) {
			return InteractionResult.FAIL;
		}

		final Catenary catenary = new Catenary(startPosition, endPosition, startOffset, endOffset, catenaryType);
		final MSDNeoForgeRuntime runtime = MSDNeoForgeRuntime.getInstance();
		if (!catenary.isValid() || runtime == null || !runtime.sendUpdate(level, new MSDUpdateDataRequest(runtime.newClientData()).addCatenary(catenary))) {
			return InteractionResult.FAIL;
		}

		level.setBlock(firstPos, firstState.setValue(CatenaryNode.IS_CONNECTED, true), 3);
		level.setBlock(secondPos, secondState.setValue(CatenaryNode.IS_CONNECTED, true), 3);
		return InteractionResult.SUCCESS;
	}

	public static InteractionResult remove(ServerLevel level, BlockPos firstPos, BlockPos secondPos, BlockState firstState, BlockState secondState) {
		final String catenaryId = TwoPositionsBase.getHexId(toPosition(firstPos), toPosition(secondPos));
		final MSDNeoForgeRuntime runtime = MSDNeoForgeRuntime.getInstance();
		if (runtime == null || !runtime.sendDelete(level, new MSDDeleteDataRequest().addCatenaryId(catenaryId))) {
			return InteractionResult.FAIL;
		}

		return InteractionResult.SUCCESS;
	}

	private static Position toPosition(BlockPos pos) {
		return new Position(pos.getX(), pos.getY(), pos.getZ());
	}
}
