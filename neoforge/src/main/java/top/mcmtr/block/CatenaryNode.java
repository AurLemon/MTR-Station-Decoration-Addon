package top.mcmtr.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.mtr.core.data.Position;
import top.mcmtr.core.data.OffsetPosition;
import top.mcmtr.core.operation.MSDDeleteDataRequest;
import top.mcmtr.init.MSDNeoForgeRuntime;

public interface CatenaryNode {

	BooleanProperty IS_CONNECTED = BooleanProperty.create("is_connected");

	interface Endpoint {
		double getOffsetX();
		double getOffsetY();
		double getOffsetZ();

		default OffsetPosition offset() {
			return new OffsetPosition(getOffsetX(), getOffsetY(), getOffsetZ());
		}
	}

	static Position position(BlockPos pos) {
		return new Position(pos.getX(), pos.getY(), pos.getZ());
	}

	static void onReplaced(BlockState oldState, Level level, BlockPos pos, BlockState newState) {
		if (oldState.is(newState.getBlock()) || !(level instanceof ServerLevel serverLevel)) {
			return;
		}
		final MSDNeoForgeRuntime runtime = MSDNeoForgeRuntime.getInstance();
		if (runtime != null) {
			runtime.sendDelete(serverLevel, new MSDDeleteDataRequest().addCatenaryNodePosition(position(pos)));
		}
	}
}
