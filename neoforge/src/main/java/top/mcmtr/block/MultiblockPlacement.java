package top.mcmtr.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;

final class MultiblockPlacement {

	private MultiblockPlacement() {
	}

	static boolean canPlace(BlockPlaceContext context, BlockPos target) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		return !level.isOutsideBuildHeight(target) && level.getWorldBorder().isWithinBounds(target)
				&& level.hasChunkAt(target) && (player == null || level.mayInteract(player, target)
				&& player.mayUseItemAt(target, context.getClickedFace(), context.getItemInHand()));
	}
}
