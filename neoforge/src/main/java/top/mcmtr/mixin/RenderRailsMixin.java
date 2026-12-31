package top.mcmtr.mixin;

import org.mtr.render.RenderRails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.mcmtr.render.CatenaryRenderer;

@Mixin(RenderRails.class)
public abstract class RenderRailsMixin {

	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/phys/Vec3;)V",
			at = @At("HEAD"), remap = false, require = 1)
	private static void msd$renderCatenaries(CallbackInfo ci) {
		CatenaryRenderer.render();
	}
}
