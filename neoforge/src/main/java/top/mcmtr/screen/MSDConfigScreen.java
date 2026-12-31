package top.mcmtr.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.widget.ExtendedSlider;
import top.mcmtr.mod.config.Config;
import top.mcmtr.render.CatenaryRenderer;

public final class MSDConfigScreen extends Screen {

	private final Screen parent;
	private ExtendedSlider segmentLength;
	private ExtendedSlider pidsDistance;
	private ExtendedSlider signDistance;
	private ExtendedSlider textDistance;
	private ExtendedSlider curvature;

	public MSDConfigScreen(Screen parent) {
		super(Component.translatable("gui.msd.options"));
		this.parent = parent;
		Config.refreshProperties();
	}

	@Override
	protected void init() {
		segmentLength = slider(0, "rigid_catenary_segment_length", 1, 4, segmentLength, Config.getRigidCatenarySegmentLength());
		pidsDistance = slider(1, "pids_view_distance", 4, 256, pidsDistance, Config.getYuuniPIDSMaxViewDistance());
		signDistance = slider(2, "railway_sign_view_distance", 4, 256, signDistance, Config.getYamanoteRailwaySignMaxViewDistance());
		textDistance = slider(3, "custom_text_view_distance", 4, 256, textDistance, Config.getCustomTextSignMaxViewDistance());
		curvature = slider(4, "electric_curvature_scale", 10, 800, curvature, Config.getElectricCurvatureScale());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(width / 2 - 75, height / 2 + 65, 150, 20).build());
	}

	private ExtendedSlider slider(int row, String key, int min, int max, ExtendedSlider previous, int initial) {
		final int sliderWidth = Math.min(width - 24, 320);
		return addRenderableWidget(new ExtendedSlider((width - sliderWidth) / 2, height / 2 - 60 + row * 24, sliderWidth, 20,
				Component.translatable("options.msd." + key).append("  "), Component.empty(),
				min, max, previous == null ? initial : previous.getValueInt(), 1, 0, true));
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		graphics.drawCenteredString(font, title, width / 2, height / 2 - 80, 0xFFFFFF);
	}

	@Override
	public void onClose() {
		final boolean rebuild = Config.getRigidCatenarySegmentLength() != segmentLength.getValueInt()
				|| Config.getElectricCurvatureScale() != curvature.getValueInt();
		Config.save(segmentLength.getValueInt(), pidsDistance.getValueInt(), signDistance.getValueInt(),
				textDistance.getValueInt(), curvature.getValueInt());
		if (rebuild) {
			CatenaryRenderer.refreshGeometry();
		}
		minecraft.setScreen(parent);
	}
}
