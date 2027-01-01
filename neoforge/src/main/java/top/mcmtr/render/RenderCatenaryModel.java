package top.mcmtr.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.mtr.MTRClient;
import org.mtr.block.IBlock;
import org.mtr.client.IDrawing;
import org.mtr.client.CustomResourceLoader;
import org.mtr.render.BlockEntityRendererExtension;
import org.mtr.render.MainRenderer;
import org.mtr.render.QueuedRenderLayer;
import org.mtr.render.RenderRails;
import org.mtr.render.StoredMatrixTransformations;
import top.mcmtr.block.BlockCatenaryWithModel;

public class RenderCatenaryModel extends BlockEntityRendererExtension<BlockCatenaryWithModel.BlockCatenaryWithModelEntity> {

	private static final ResourceLocation MARKER = ResourceLocation.fromNamespaceAndPath("mtr", "textures/item/eye_candy.png");

	@Override
	public AABB getRenderBoundingBox(BlockCatenaryWithModel.BlockCatenaryWithModelEntity entity) {
		// The longest bundled counterweight reaches 7.92 blocks from the origin, plus one block of edit offset.
		return new AABB(entity.getBlockPos()).inflate(9);
	}

	@Override
	public void render(
			BlockCatenaryWithModel.BlockCatenaryWithModelEntity blockEntity,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			ClientLevel level,
			LocalPlayer player,
			float partialTick,
			int packedLight,
			int packedOverlay) {
		final Direction facing = IBlock.getStatePropertySafe(blockEntity.getBlockState(), BlockCatenaryWithModel.FACING);
		// Anchor the model in world space so camera movement does not drag it around.
		final double x = 0.5 + blockEntity.getBlockPos().getX();
		final double y = blockEntity.getBlockPos().getY();
		final double z = 0.5 + blockEntity.getBlockPos().getZ();
		final StoredMatrixTransformations storedMatrixTransformations = new StoredMatrixTransformations(
				x,
				y,
				z);
		if (Minecraft.getInstance().screen == null && RenderRails.isHoldingRailRelated(player)) {
			// Keep the edit marker at the real block even while its model is moved or rotated.
			final StoredMatrixTransformations marker = storedMatrixTransformations.copy();
			MainRenderer.scheduleRender(MARKER, false, QueuedRenderLayer.INTERIOR, (pose, consumer, offset) -> {
				marker.transform(pose, offset);
				pose.translate(0, 0.5, 0);
				MTRClient.transformToFacePlayer(pose, x, y + 0.5, z);
				pose.mulPose(Axis.ZP.rotationDegrees(180));
				IDrawing.drawTexture(pose, consumer, -0.5F, -0.5F, 1, 1, Direction.UP, LightTexture.FULL_BRIGHT);
				pose.popPose();
			});
		}
		final var preview = CatenaryRenderer.modelAt(blockEntity.getBlockPos());
		storedMatrixTransformations.add(graphicsHolder -> {
			if (preview == null) {
				graphicsHolder.translate(blockEntity.getOffsetX(), blockEntity.getOffsetY(), blockEntity.getOffsetZ());
			} else {
				graphicsHolder.translate(preview.x(), preview.y(), preview.z());
			}
			graphicsHolder.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
			graphicsHolder.mulPose(Axis.XP.rotationDegrees((float) blockEntity.getRotationX() + 180));
			graphicsHolder.mulPose(Axis.YP.rotationDegrees((float) (preview == null ? blockEntity.getRotationY() : preview.rotation())));
			graphicsHolder.mulPose(Axis.ZP.rotationDegrees((float) blockEntity.getRotationZ()));
		});
		CustomResourceLoader.getObjectById(blockEntity.getCatenaryModel().getModelId(), objectResource ->
				objectResource.render(storedMatrixTransformations, packedLight));
	}
}
