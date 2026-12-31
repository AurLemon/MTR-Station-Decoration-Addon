package top.mcmtr.packet;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.mtr.packet.PacketHandler;
import org.mtr.packet.PacketBufferReceiver;
import org.mtr.packet.PacketBufferSender;
import top.mcmtr.init.MSDNeoForgeRuntime;
import top.mcmtr.block.AbstractStandingSignBlock;

public final class MSDPacketUpdateCustomText extends PacketHandler {

	public static final int MAX_MESSAGE_LENGTH = 2048;

	static int checkedRows(int rows) {
		if (rows != 1 && rows != 3) throw new IllegalArgumentException("Invalid standing sign size");
		return rows;
	}

	private final BlockPos blockPos;
	private final String[] messages;

	public MSDPacketUpdateCustomText(PacketBufferReceiver packetBufferReceiver) {
		blockPos = BlockPos.of(packetBufferReceiver.readLong());
		messages = new String[checkedRows(packetBufferReceiver.readInt())];
		for (int i = 0; i < messages.length; i++) {
			messages[i] = packetBufferReceiver.readString();
			if (messages[i].length() > MAX_MESSAGE_LENGTH) throw new IllegalArgumentException("Standing sign text too long");
		}
	}

	public MSDPacketUpdateCustomText(BlockPos blockPos, String[] messages) {
		this.blockPos = blockPos;
		this.messages = messages.clone();
	}

	@Override
	public void write(PacketBufferSender packetBufferSender) {
		packetBufferSender.writeLong(blockPos.asLong());
		packetBufferSender.writeInt(messages.length);
		for (final String message : messages) {
			packetBufferSender.writeString(message == null ? "" : message);
		}
	}

	@Override
	public void runServer(MinecraftServer minecraftServer, ServerPlayer serverPlayer) {
		if (!MSDNeoForgeRuntime.canEditWithBrush(serverPlayer, blockPos)) return;
		final BlockEntity blockEntity = serverPlayer.level().getBlockEntity(blockPos);
		if (blockEntity instanceof AbstractStandingSignBlock.StandingSignBlockEntity standingSignBlockEntity && standingSignBlockEntity.messageCount() == messages.length) {
			standingSignBlockEntity.setMessages(messages);
		}
	}
}
