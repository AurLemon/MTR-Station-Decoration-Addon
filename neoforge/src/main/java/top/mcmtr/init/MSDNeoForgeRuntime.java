package top.mcmtr.init;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.mtr.core.data.Position;
import org.mtr.core.serializer.SerializedDataBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import top.mcmtr.block.CatenaryNode;
import top.mcmtr.core.MSDMain;
import top.mcmtr.core.data.Catenary;
import top.mcmtr.core.data.MSDData;
import top.mcmtr.core.data.OffsetPosition;
import top.mcmtr.core.data.RigidCatenary;
import top.mcmtr.core.operation.MSDDeleteDataRequest;
import top.mcmtr.core.operation.MSDDeleteDataResponse;
import top.mcmtr.core.operation.MSDResetDataRequest;
import top.mcmtr.core.operation.MSDUpdateDataRequest;
import top.mcmtr.core.servlet.MSDOperationProcessor;
import top.mcmtr.core.servlet.OperationType;
import top.mcmtr.core.simulation.MSDSimulator;

public final class MSDNeoForgeRuntime {

	private static final Logger LOGGER = LoggerFactory.getLogger("MTR Station Decoration Addon Runtime");
	private static final int AUTOSAVE_INTERVAL_MILLIS = 30_000;
	private static final boolean USE_THREADED_SIMULATION = false;
	private static MSDNeoForgeRuntime instance;

	private final Map<ServerPlayer, CatenarySubscription> subscribers = new WeakHashMap<>();
	private final Map<ResourceLocation, Long> revisions = new HashMap<>();
	private final Map<ResourceLocation, MSDSimulator> dynamicSimulators = new HashMap<>();
	private final Map<ServerLevel, Set<ChunkPos>> loadedChunks = new HashMap<>();
	private MSDMain main;
	private Path rootPath;
	private long lastSavedMillis;
	private long nextRevision = 1L;
	private String[] dimensions = new String[0];

	public MSDNeoForgeRuntime() {
		instance = this;
		NeoForge.EVENT_BUS.addListener(this::onServerStarted);
		NeoForge.EVENT_BUS.addListener(this::onChunkLoad);
		NeoForge.EVENT_BUS.addListener(this::onLevelSave);
		NeoForge.EVENT_BUS.addListener(this::onLevelUnload);
		NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedIn);
		NeoForge.EVENT_BUS.addListener(this::onPlayerLoggedOut);
		NeoForge.EVENT_BUS.addListener(this::onPlayerChangedDimension);
		NeoForge.EVENT_BUS.addListener(this::onPlayerRespawn);
		NeoForge.EVENT_BUS.addListener(this::onServerTickPost);
		NeoForge.EVENT_BUS.addListener(this::onServerStopping);
	}

	@Nullable
	public static MSDNeoForgeRuntime getInstance() {
		return instance;
	}

	private void onServerStarted(ServerStartedEvent event) {
		final var server = event.getServer();
		final java.util.ArrayList<String> dimensions = new java.util.ArrayList<>();
		final Set<ServerLevel> activeLevels = new HashSet<>();
		for (final ServerLevel level : server.getAllLevels()) {
			activeLevels.add(level);
			dimensions.add(worldId(level));
		}

		synchronized (loadedChunks) {
			loadedChunks.keySet().retainAll(activeLevels);
		}
		subscribers.clear();
		revisions.clear();
		dynamicSimulators.clear();

		this.dimensions = dimensions.toArray(String[]::new);
		rootPath = server.getWorldPath(LevelResource.ROOT).resolve("msd");
		lastSavedMillis = System.currentTimeMillis();
		main = new MSDMain(
				rootPath,
				USE_THREADED_SIMULATION,
				this.dimensions
		);
		LOGGER.info("Initialized MSD NeoForge runtime for {} dimension(s)", dimensions.size());
	}

	private void onChunkLoad(ChunkEvent.Load event) {
		if (event.getLevel() instanceof ServerLevel level) {
			// ChunkEvent.Load fires before the chunk is ready for block updates.
			synchronized (loadedChunks) {
				loadedChunks.computeIfAbsent(level, ignored -> new HashSet<>()).add(event.getChunk().getPos());
			}
		}
	}

	private void onLevelSave(LevelEvent.Save event) {
		if (main == null || !(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		final MSDSimulator data = existingSimulator(level);
		if (data != null) {
			data.save();
			if (!USE_THREADED_SIMULATION) {
				data.tick();
			}
		}
	}

	private void onLevelUnload(LevelEvent.Unload event) {
		if (!(event.getLevel() instanceof ServerLevel level)) {
			return;
		}
		synchronized (loadedChunks) {
			loadedChunks.remove(level);
		}
		final ResourceLocation dimKey = level.dimension().location();
		revisions.remove(dimKey);
		final MSDSimulator dynamic = dynamicSimulators.remove(dimKey);
		if (dynamic != null) {
			try {
				dynamic.stop();
			} catch (Exception e) {
				LOGGER.error("Failed to stop MSD simulator for unloaded dimension {}", dimKey, e);
			}
		}
	}

	private void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			subscribers.remove(player);
		}
	}

	private void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			subscribers.remove(player);
		}
		if (main != null) {
			saveAll();
			lastSavedMillis = System.currentTimeMillis();
		}
	}

	private void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			subscribers.remove(player);
		}
	}

	private void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			subscribers.remove(player);
		}
	}

	private void reconcileNodes(ServerLevel level, Set<ChunkPos> positions) {
		final var data = simulator(level);
		if (data == null) return;
		for (final ChunkPos chunkPos : positions) {
			final var chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
			if (chunk == null) continue;
			for (final BlockPos pos : java.util.List.copyOf(chunk.getBlockEntities().keySet())) {
				final var state = chunk.getBlockState(pos);
				if (!(state.getBlock() instanceof CatenaryNode)) continue;
				final Position position = CatenaryNode.position(pos);
				final boolean connected = data.positionsToCatenary.containsKey(position) || data.positionsToRigidCatenary.containsKey(position);
				if (state.getValue(CatenaryNode.IS_CONNECTED) != connected) {
					level.setBlock(pos, state.setValue(CatenaryNode.IS_CONNECTED, connected), Block.UPDATE_CLIENTS);
				}
			}
		}
	}

	private void onServerTickPost(ServerTickEvent.Post event) {
		if (main == null) {
			return;
		}

		if (!USE_THREADED_SIMULATION) {
			tickAll();
		}

		final Map<ServerLevel, Set<ChunkPos>> pending;
		synchronized (loadedChunks) {
			if (loadedChunks.isEmpty()) {
				pending = Map.of();
			} else {
				pending = new HashMap<>(loadedChunks);
				loadedChunks.clear();
			}
		}
		pending.forEach(this::reconcileNodes);

		for (final ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
			if (player.connection == null || player.hasDisconnected()) {
				subscribers.remove(player);
				continue;
			}
			final ServerLevel level = player.serverLevel();
			final MSDSimulator simulator = simulator(level);
			if (simulator == null) {
				subscribers.remove(player);
				continue;
			}
			try {
				subscribers.computeIfAbsent(player, ignored -> new CatenarySubscription())
						.update(player, simulator, revisions.getOrDefault(level.dimension().location(), 0L));
			} catch (Exception e) {
				subscribers.remove(player);
				LOGGER.warn("Failed to sync catenary state to player {}", player.getScoreboardName(), e);
			}
		}

		final long currentMillis = System.currentTimeMillis();
		if (currentMillis - lastSavedMillis > AUTOSAVE_INTERVAL_MILLIS) {
			saveAll();
			lastSavedMillis = currentMillis;
		}
	}

	private void onServerStopping(ServerStoppingEvent event) {
		if (main == null) {
			return;
		}

		synchronized (loadedChunks) {
			loadedChunks.clear();
		}
		subscribers.clear();
		revisions.clear();
		final MSDMain stoppingMain = main;
		main = null;
		rootPath = null;
		dimensions = new String[0];
		try {
			stoppingMain.stop();
		} catch (Exception e) {
			LOGGER.error("Failed to stop MSD main runtime", e);
		}
		for (final var entry : dynamicSimulators.entrySet()) {
			try {
				entry.getValue().stop();
			} catch (Exception e) {
				LOGGER.error("Failed to stop MSD dynamic simulator for {}", entry.getKey(), e);
			}
		}
		dynamicSimulators.clear();
		LOGGER.info("Stopped MSD NeoForge runtime");
	}

	public MSDData newClientData() {
		return new MSDData() {
		};
	}

	public boolean sendUpdate(ServerLevel level, MSDUpdateDataRequest request) {
		return send(level, OperationType.UPDATE_DATA, request);
	}

	public boolean sendDelete(ServerLevel level, MSDDeleteDataRequest request) {
		return send(level, OperationType.DELETE_DATA, request);
	}

	public boolean saveNow() {
		if (main == null) {
			return false;
		}
		saveAll();
		if (!USE_THREADED_SIMULATION) {
			tickAll();
		}
		lastSavedMillis = System.currentTimeMillis();
		return true;
	}

	@Nullable
	public RigidCatenary getRigidCatenary(ServerLevel level, BlockPos pos) {
		final MSDSimulator data = simulator(level);
		return data == null ? null : data.getRigidCatenary(CatenaryNode.position(pos));
	}

	@Nullable
	public Catenary getCatenary(ServerLevel level, BlockPos pos) {
		final MSDSimulator data = simulator(level);
		return data == null ? null : data.getCatenary(CatenaryNode.position(pos));
	}

	@Nullable
	private MSDSimulator existingSimulator(ServerLevel level) {
		if (main == null) {
			return null;
		}
		final MSDSimulator builtIn = main.getManualSimulator(getWorldIndex(level));
		return builtIn != null ? builtIn : dynamicSimulators.get(level.dimension().location());
	}

	@Nullable
	private MSDSimulator simulator(ServerLevel level) {
		if (main == null) {
			return null;
		}
		final MSDSimulator existing = existingSimulator(level);
		if (existing != null || rootPath == null) {
			return existing;
		}
		final ResourceLocation dimKey = level.dimension().location();
		final String worldId = worldId(level);
		final MSDSimulator created = new MSDSimulator(worldId, rootPath);
		dynamicSimulators.put(dimKey, created);
		LOGGER.info("Initialized MSD simulator for dynamically loaded dimension {}", dimKey);
		return created;
	}

	private void tickAll() {
		main.manualTick();
		dynamicSimulators.values().forEach(MSDSimulator::tick);
	}

	private void saveAll() {
		main.save();
		dynamicSimulators.values().forEach(MSDSimulator::save);
	}

	@Nullable
	public RigidCatenary getFacingRigidCatenary(ServerPlayer player, BlockPos pos) {
		final MSDSimulator data = simulator(player.serverLevel());
		if (data == null) return null;
		final var branches = data.positionsToRigidCatenary.get(CatenaryNode.position(pos));
		if (branches == null) return null;
		final double yaw = player.getYRot() + 90;
		double best = Double.POSITIVE_INFINITY;
		RigidCatenary result = null;
		for (final var entry : branches.entrySet()) {
			final Position end = entry.getKey();
			final double angle = Math.toDegrees(Math.atan2(end.getZ() - pos.getZ(), end.getX() - pos.getX()));
			final double delta = Math.abs(net.minecraft.util.Mth.wrapDegrees(angle - yaw));
			if (delta < best) {
				best = delta;
				result = entry.getValue();
			}
		}
		return result;
	}

	public boolean resetOffset(ServerLevel level, BlockPos pos, double x, double y, double z) {
		if (!(Math.abs(x) <= 1 && Math.abs(y) <= 1 && Math.abs(z) <= 1)) return false;
		final MSDSimulator data = simulator(level);
		if (data == null) return false;
		final Position position = CatenaryNode.position(pos);
		final var branches = data.positionsToCatenary.get(position);
		if (branches == null) return true;
		final OffsetPosition offset = new OffsetPosition(x, y, z);
		for (final Catenary wire : branches.values()) {
			if (!Catenary.verifyPosition(wire.getPosition1(), wire.getPosition2(),
					wire.getPosition1().equals(position) ? offset : wire.getOffsetPositionStart(),
					wire.getPosition2().equals(position) ? offset : wire.getOffsetPositionEnd())) return false;
		}
		return send(level, OperationType.RESET_DATA, new MSDResetDataRequest(data).addCatenaryNodePosition(position).addOffsetPosition(offset));
	}

	public boolean updateShape(ServerPlayer player, String id, RigidCatenary.Shape shape, double radius) {
		final ServerLevel level = player.serverLevel();
		final MSDSimulator data = simulator(level);
		if (data == null || !Double.isFinite(radius) || radius < 0) return false;
		final RigidCatenary wire = data.rigidCatenaryIdMap.get(id);
		if (wire == null || radius > wire.rigidCatenaryMath.getMaxVerticalRadius()) return false;
		final var endpoints = new org.mtr.libraries.it.unimi.dsi.fastutil.objects.ObjectArraySet<Position>();
		wire.writePositions(endpoints);
		// The brush only needs to reach one end, but changing the wire affects both.
		if (endpoints.stream().anyMatch(position -> !level.mayInteract(player, blockPos(position)))) return false;
		if (endpoints.stream().noneMatch(position -> canEditWithBrush(player, blockPos(position)))) return false;
		return sendUpdate(level, new MSDUpdateDataRequest(data).addRigidCatenary(RigidCatenary.copy(wire, shape, radius)));
	}

	public static boolean canEditWithBrush(ServerPlayer player, BlockPos pos) {
		return player.isHolding(org.mtr.registry.Items.BRUSH.get()) && canEdit(player, pos);
	}

	public static boolean canEdit(ServerPlayer player, BlockPos pos) {
		return player.serverLevel().hasChunkAt(pos) && player.canInteractWithBlock(pos, 1)
				&& player.serverLevel().mayInteract(player, pos) && player.mayBuild();
	}

	private static BlockPos blockPos(Position position) {
		return new BlockPos((int) position.getX(), (int) position.getY(), (int) position.getZ());
	}

	private boolean send(ServerLevel level, String key, SerializedDataBase request) {
		final MSDSimulator data = simulator(level);
		if (data == null) return false;
		// NeoForge runs the simulator on the server thread. Apply through the shared core
		// before changing block states, and only refresh observers of the edited dimension.
		final SerializedDataBase result = MSDOperationProcessor.process(key, request, data);
		if (result == null) return false;
		if (result instanceof MSDDeleteDataResponse deleted) {
			deleted.iterateCatenaryNodePosition(position -> {
				final BlockPos pos = blockPos(position);
				if (!level.hasChunkAt(pos)) return;
				final var state = level.getBlockState(pos);
				if (state.getBlock() instanceof CatenaryNode && state.getValue(CatenaryNode.IS_CONNECTED)) {
					level.setBlock(pos, state.setValue(CatenaryNode.IS_CONNECTED, false), Block.UPDATE_ALL);
				}
			});
		}
		revisions.put(level.dimension().location(), nextRevision++);
		return true;
	}

	private static String worldId(ServerLevel level) {
		final ResourceLocation location = level.dimension().location();
		return location.getNamespace() + "/" + location.getPath();
	}

	private int getWorldIndex(ServerLevel level) {
		final String worldId = worldId(level);
		for (int i = 0; i < dimensions.length; i++) {
			if (dimensions[i].equals(worldId)) {
				return i;
			}
		}
		return -1;
	}
}
