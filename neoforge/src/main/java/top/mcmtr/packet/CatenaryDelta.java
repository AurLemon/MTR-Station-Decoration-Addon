package top.mcmtr.packet;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import top.mcmtr.init.MSDNeoForge;

/** Ordered, server-only deltas. A reset starts a new player/dimension subscription. */
public record CatenaryDelta(ResourceLocation dimension, boolean reset, List<String> removed,
		List<String> ordinary, List<String> rigid) implements CustomPacketPayload {

	private static final Type<CatenaryDelta> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MSDNeoForge.MOD_ID, "catenary_delta"));
	private static final StreamCodec<ByteBuf, List<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(128));
	private static final StreamCodec<ByteBuf, CatenaryDelta> CODEC = StreamCodec.composite(
			ResourceLocation.STREAM_CODEC, CatenaryDelta::dimension,
			ByteBufCodecs.BOOL, CatenaryDelta::reset,
			STRINGS, CatenaryDelta::removed,
			STRINGS, CatenaryDelta::ordinary,
			STRINGS, CatenaryDelta::rigid,
			CatenaryDelta::new);
	private static volatile Consumer<CatenaryDelta> clientHandler = ignored -> {};

	public static void setClientHandler(Consumer<CatenaryDelta> handler) {
		clientHandler = Objects.requireNonNull(handler);
	}

	public static void register(RegisterPayloadHandlersEvent event) {
		event.registrar("1").playToClient(TYPE, CODEC, (packet, context) -> clientHandler.accept(packet));
	}

	@Override
	public Type<CatenaryDelta> type() {
		return TYPE;
	}
}
