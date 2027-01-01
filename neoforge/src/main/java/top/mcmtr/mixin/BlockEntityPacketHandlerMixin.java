package top.mcmtr.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.mtr.packet.BlockEntityPacketHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.mcmtr.block.YamanoteRailwaySignBlock;
import top.mcmtr.packet.RailwaySignEdit;

@Mixin(BlockEntityPacketHandler.class)
public abstract class BlockEntityPacketHandlerMixin {

	// The shared MTR setData(Level) callback no longer has the sending player.
	@Inject(method = "runServer", at = @At("HEAD"), cancellable = true, remap = false)
	private void msd$checkSignEdit(MinecraftServer server, ServerPlayer player, CallbackInfo ci) {
		if (!((Object) this instanceof RailwaySignEdit edit)) return;
		BlockPos pos = edit.msd$signPosition();
		if (!player.serverLevel().hasChunkAt(pos)) {
			ci.cancel();
			return;
		}
		BlockState state = player.serverLevel().getBlockState(pos);
		if (state.getBlock() instanceof YamanoteRailwaySignBlock sign && !sign.canEdit(player, pos, state)) {
			ci.cancel();
		}
	}
}
