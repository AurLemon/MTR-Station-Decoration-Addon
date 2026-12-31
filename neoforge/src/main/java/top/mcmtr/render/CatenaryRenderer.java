package top.mcmtr.render;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.mtr.client.IDrawing;
import org.mtr.core.data.Position;
import org.mtr.core.serializer.JsonReader;
import org.mtr.core.tool.Utilities;
import org.mtr.render.MainRenderer;
import org.mtr.render.QueuedRenderLayer;
import top.mcmtr.block.CatenaryNode;
import top.mcmtr.core.data.Catenary;
import top.mcmtr.core.data.OffsetPosition;
import top.mcmtr.core.data.RigidCatenary;
import top.mcmtr.packet.CatenaryDelta;

public final class CatenaryRenderer {

	private static final ResourceLocation CATENARY_TEXTURE = ResourceLocation.fromNamespaceAndPath("msd", "textures/block/overhead_line.png");
	private static final ResourceLocation RIGID_CATENARY_TEXTURE = ResourceLocation.fromNamespaceAndPath("msd", "textures/block/rigid_overhead_line.png");
	private static final Map<String, Catenary> ordinary = new HashMap<>();
	private static final Map<String, RigidCatenary> rigid = new HashMap<>();
	private static final Map<String, Catenary> preview = new HashMap<>();
	private static RigidCatenary rigidPreview;
	private static ModelPreview modelPreview;
	private static ResourceLocation dimension;

	public record ModelPreview(BlockPos pos, double x, double y, double z, double rotation) {
	}

	private CatenaryRenderer() {
	}

	public static void reset() {
		dimension = null;
		ordinary.clear();
		rigid.clear();
		clearPreview();
	}

	public static void receive(CatenaryDelta delta) {
		if (delta.reset()) {
			dimension = delta.dimension();
			ordinary.clear();
			rigid.clear();
			clearPreview();
		}
		if (!delta.dimension().equals(dimension)) return;
		for (final String key : delta.removed()) {
			if (key.startsWith("r")) rigid.remove(key.substring(1));
			else ordinary.remove(key.substring(1));
		}
		for (final String json : delta.ordinary()) {
			final Catenary wire = new Catenary(new JsonReader(Utilities.parseJson(json)));
			ordinary.put(wire.getHexId(), wire);
		}
		for (final String json : delta.rigid()) {
			final RigidCatenary wire = new RigidCatenary(new JsonReader(Utilities.parseJson(json)));
			rigid.put(wire.getHexId(), wire);
		}
		if (modelPreview != null) {
			final ModelPreview active = modelPreview;
			modelPreview = null;
			preview(active);
		}
	}

	public static void refreshGeometry() {
		ordinary.replaceAll((id, wire) -> Catenary.copy(wire, wire.getOffsetPositionStart(), wire.getOffsetPositionEnd()));
		rigid.replaceAll((id, wire) -> RigidCatenary.copy(wire, wire.rigidCatenaryMath.getShape(), wire.rigidCatenaryMath.getVerticalRadius()));
		clearPreview();
	}

	public static void clearPreview() {
		preview.clear();
		modelPreview = null;
		rigidPreview = null;
	}

	public static ModelPreview modelAt(BlockPos pos) {
		return modelPreview != null && modelPreview.pos().equals(pos) ? modelPreview : null;
	}

	public static void preview(ModelPreview edit) {
		if (edit.equals(modelPreview)) return;
		modelPreview = edit;
		preview.clear();
		final Position position = CatenaryNode.position(edit.pos());
		final OffsetPosition offset = new OffsetPosition(edit.x(), edit.y(), edit.z());
		ordinary.forEach((id, wire) -> {
			final boolean first = wire.getPosition1().equals(position);
			if (first || wire.getPosition2().equals(position)) {
				final Catenary updated = Catenary.copy(wire, first ? offset : wire.getOffsetPositionStart(), first ? wire.getOffsetPositionEnd() : offset);
				if (updated.isValid()) preview.put(id, updated);
			}
		});
	}

	public static void preview(RigidCatenary wire) {
		rigidPreview = wire;
	}

	public static void render() {
		final Minecraft client = Minecraft.getInstance();
		final ClientLevel level = client.level;
		if (level == null || client.player == null || !level.dimension().location().equals(dimension)) return;
		final Vec3 camera = client.gameRenderer.getMainCamera().getPosition();
		final Position center = CatenaryNode.position(BlockPos.containing(camera));
		final int radius = client.options.getEffectiveRenderDistance() * 16;
		final var frustum = client.levelRenderer.getFrustum();
		ordinary.forEach((id, original) -> {
			final Catenary wire = preview.getOrDefault(id, original);
			if (!wire.isValid() || !wire.closeTo(center, radius)) return;
			final Position a = wire.getPosition1();
			final Position b = wire.getPosition2();
			// Allow for model adjustments, the top carrier and the maximum electric dip.
			final AABB bounds = new AABB(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()).inflate(2, 10, 2);
			if (frustum != null && !frustum.isVisible(bounds)) return;
			switch (wire.getCatenaryType()) {
				case CATENARY -> renderContactWire(level, wire, true);
				case RIGID_SOFT_CATENARY -> renderContactWire(level, wire, false);
				case ELECTRIC -> MainRenderer.scheduleRender(QueuedRenderLayer.LINES, (pose, consumer, offset) ->
						wire.catenaryMath.render((x1, y1, z1, x2, y2, z2, count, i, base, sinX, sinZ, increment) ->
								IDrawing.drawLineInWorld(pose, consumer,
										(float) (x1 - offset.x), (float) (y1 - offset.y + 0.5), (float) (z1 - offset.z),
										(float) (x2 - offset.x), (float) (y2 - offset.y + 0.5), (float) (z2 - offset.z), 0xFF000000)));
				default -> { }
			}
		});
		rigid.forEach((id, original) -> {
			final RigidCatenary wire = rigidPreview != null && id.equals(rigidPreview.getHexId()) ? rigidPreview : original;
			if (wire.closeTo(center, radius) && wire.isValid()) renderRigidCatenaryStandard(level, wire);
		});
	}

	private static void renderContactWire(ClientLevel level, Catenary wire, boolean withMessenger) {
		wire.catenaryMath.render((x1, y1, z1, x2, y2, z2, count, i, base, sinX, sinZ, increment) -> {
			final int light = LevelRenderer.getLightColor(level, BlockPos.containing(x1, y1, z1));
			final double nextBase = count < 8 ? base : i < count / 2 - increment ? base * 0.5 : i >= count / 2 ? base * 2 : base;
			final double top1 = y1 + (withMessenger ? 0.65 + base : 1D / 32);
			final double top2 = y2 + (withMessenger ? 0.65 + nextBase : 1D / 32);
			final float v = withMessenger ? 1F : 1F / 32;
			MainRenderer.scheduleRender(CATENARY_TEXTURE, false, QueuedRenderLayer.EXTERIOR, (pose, consumer, offset) -> {
				// MTR 4.1 advances V on the first edge. Pair each upper vertex with the lower
				// vertex at the same end, so the texture's two horizontal wires follow the span.
				IDrawing.drawTexture(pose, consumer, x1, top1, z1, x1, y1, z1, x2, y2, z2, x2, top2, z2,
						offset, 0, 0, 1, v, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x2, top2, z2, x2, y2, z2, x1, y1, z1, x1, top1, z1,
						offset, 1, 0, 0, v, Direction.UP, -1, light);
				// Give the lower contact strip width when viewed from above or below.
				IDrawing.drawTexture(pose, consumer, x1 - sinX, y1, z1 + sinZ, x1 + sinX, y1, z1 - sinZ,
						x2 + sinX, y2, z2 - sinZ, x2 - sinX, y2, z2 + sinZ, offset, 0, 0, 1, 1F / 32, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x2 - sinX, y2, z2 + sinZ, x2 + sinX, y2, z2 - sinZ,
						x1 + sinX, y1, z1 - sinZ, x1 - sinX, y1, z1 + sinZ, offset, 1, 0, 0, 1F / 32, Direction.UP, -1, light);
			});
		});
	}

	private static void renderRigidCatenaryStandard(ClientLevel clientWorld, RigidCatenary rigidCatenary) {
		rigidCatenary.rigidCatenaryMath.render((x1, z1, x2, z2, x3, z3, x4, z4, x5, z5, x6, z6, x7, z7, x8, z8, y1, y2) -> {
			final BlockPos blockPos = BlockPos.containing(x1, y1, z1);
			final int light = LevelRenderer.getLightColor(clientWorld, blockPos);
			MainRenderer.scheduleRender(RIGID_CATENARY_TEXTURE, false, QueuedRenderLayer.EXTERIOR, (pose, consumer, offset) -> {
				IDrawing.drawTexture(pose, consumer, x1, y1, z1, x2, y1, z2, x3, y2, z3, x4, y2, z4, offset, 0.0F, 0.0F, 1.0F, 0.03125F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x3, y2, z3, x2, y1, z2, x1, y1, z1, x4, y2, z4, offset, 0.0F, 0.03125F, 1.0F, 0.0F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x1, y1, z1, x5, y1 + 0.125F, z5, x8, y2 + 0.125F, z8, x4, y2, z4, offset, 0.0F, 0.5F, 1.0F, 1.0F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x8, y2 + 0.125F, z8, x5, y1 + 0.125F, z5, x1, y1, z1, x4, y2, z4, offset, 0.0F, 1.0F, 1.0F, 0.5F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x2, y1, z2, x6, y1 + 0.125F, z6, x7, y2 + 0.125F, z7, x3, y2, z3, offset, 0.0F, 0.5F, 1.0F, 1.0F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x7, y2 + 0.125F, z7, x6, y1 + 0.125F, z6, x2, y1, z2, x3, y2, z3, offset, 0.0F, 1.0F, 1.0F, 0.5F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x5, y1 + 0.125F, z5, x6, y1 + 0.125F, z6, x7, y2 + 0.125F, z7, x8, y2 + 0.125F, z8, offset, 0.0F, 0.5F, 1.0F, 1.0F, Direction.UP, -1, light);
				IDrawing.drawTexture(pose, consumer, x7, y2 + 0.125F, z7, x6, y1 + 0.125F, z6, x5, y1 + 0.125F, z5, x8, y2 + 0.125F, z8, offset, 0.0F, 1.0F, 1.0F, 0.5F, Direction.UP, -1, light);
			});
		});
	}
}
