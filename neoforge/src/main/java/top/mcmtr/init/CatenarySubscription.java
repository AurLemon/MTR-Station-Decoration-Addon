package top.mcmtr.init;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.mtr.core.data.Position;
import org.mtr.core.serializer.SerializedDataBase;
import org.mtr.core.tool.Utilities;
import top.mcmtr.core.data.Catenary;
import top.mcmtr.core.data.MSDData;
import top.mcmtr.packet.CatenaryDelta;

/** Per-player server view. Core replaces wire objects on every edit, so identity detects changed geometry. */
final class CatenarySubscription {

	private ResourceLocation dimension;
	private MSDData sourceData;
	private SectionPos section;
	private int radius;
	private long revision;
	private Map<String, SerializedDataBase> visible = Map.of();

	void update(ServerPlayer player, MSDData data, long nextRevision) {
		final ResourceLocation nextDimension = player.serverLevel().dimension().location();
		final var camera = player.getCamera();
		final SectionPos nextSection = SectionPos.of(camera.level() == player.serverLevel() ? camera.blockPosition() : player.blockPosition());
		final int nextRadius = (Math.clamp(player.requestedViewDistance(), 2, 32) + 2) * 16;
		final boolean reset = !nextDimension.equals(dimension) || sourceData != data;
		if (!reset && nextSection.equals(section) && radius == nextRadius && nextRevision == revision) {
			return;
		}
		dimension = nextDimension;
		sourceData = data;
		section = nextSection;
		radius = nextRadius;
		revision = nextRevision;
		if (reset) {
			visible = Map.of();
		}

		// Center on section midpoint so intra-section movement shifts by at most 8 blocks per axis.
		final Position center = new Position(nextSection.minBlockX() + 8, nextSection.minBlockY() + 8, nextSection.minBlockZ() + 8);
		final Map<String, SerializedDataBase> next = new HashMap<>();
		data.catenaryIdMap.forEach((id, wire) -> {
			if (wire.closeTo(center, radius)) next.put("c" + id, wire);
		});
		data.rigidCatenaryIdMap.forEach((id, wire) -> {
			if (wire.closeTo(center, radius)) next.put("r" + id, wire);
		});

		final Batch batch = new Batch(player, reset);
		visible.keySet().forEach(id -> {
			if (!next.containsKey(id)) batch.remove(id);
		});
		next.forEach((id, wire) -> {
			if (visible.get(id) != wire) batch.upsert(wire);
		});
		batch.flush();
		visible = next;
	}

	private final class Batch {
		private final ServerPlayer player;
		private boolean reset;
		private final List<String> removed = new ArrayList<>();
		private final List<String> ordinary = new ArrayList<>();
		private final List<String> rigid = new ArrayList<>();

		private Batch(ServerPlayer player, boolean reset) {
			this.player = player;
			this.reset = reset;
		}

		private void remove(String id) {
			removed.add(id);
			if (removed.size() == 128) flush();
		}

		private void upsert(SerializedDataBase wire) {
			(wire instanceof Catenary ? ordinary : rigid).add(Utilities.getJsonObjectFromData(wire).toString());
			if (ordinary.size() + rigid.size() == 128) flush();
		}

		private void flush() {
			if (reset || !removed.isEmpty() || !ordinary.isEmpty() || !rigid.isEmpty()) {
				PacketDistributor.sendToPlayer(player, new CatenaryDelta(dimension, reset, List.copyOf(removed), List.copyOf(ordinary), List.copyOf(rigid)));
				reset = false;
				removed.clear();
				ordinary.clear();
				rigid.clear();
			}
		}
	}
}
