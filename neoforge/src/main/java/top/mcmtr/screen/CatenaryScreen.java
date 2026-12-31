package top.mcmtr.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.gui.widget.ExtendedSlider;
import org.mtr.registry.RegistryClient;
import top.mcmtr.block.OldNodeBlock;
import top.mcmtr.packet.MSDPacketUpdateCatenaryNode;
import top.mcmtr.render.CatenaryRenderer;

public class CatenaryScreen extends Screen {

	private final BlockPos blockPos;
	private final Screen previousScreen;
	private final EditBox offsetXField;
	private final EditBox offsetYField;
	private final EditBox offsetZField;

	public CatenaryScreen(BlockPos blockPos, boolean isConnected, OldNodeBlock.OldNodeBlockEntity blockEntity) {
		super(Component.translatable("gui.msd.catenary_offset"));
		this.blockPos = blockPos;
		this.previousScreen = Minecraft.getInstance().screen;
		this.offsetXField = new EditBox(Minecraft.getInstance().font, 0, 0, 0, 20, Component.literal("offsetX"));
		this.offsetYField = new EditBox(Minecraft.getInstance().font, 0, 0, 0, 20, Component.literal("offsetY"));
		this.offsetZField = new EditBox(Minecraft.getInstance().font, 0, 0, 0, 20, Component.literal("offsetZ"));
		offsetXField.setValue(String.valueOf(blockEntity.getOffsetX()));
		offsetYField.setValue(String.valueOf(blockEntity.getOffsetY()));
		offsetZField.setValue(String.valueOf(blockEntity.getOffsetZ()));
	}

	@Override
	protected void init() {
		super.init();
		clearWidgets();

		final int panelWidth = Math.min(width - 20, 184);
		final int startX = 10;
		int y = 50;

		addAxis(offsetXField, startX, y + 12, panelWidth);
		y += 36;
		addAxis(offsetYField, startX, y + 12, panelWidth);
		y += 36;
		addAxis(offsetZField, startX, y + 12, panelWidth);

		y += 40;
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> saveAndClose())
				.bounds(startX, y, (panelWidth - 10) / 2, 20)
				.build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), button -> onClose())
				.bounds(startX + (panelWidth - 10) / 2 + 10, y, (panelWidth - 10) / 2, 20)
				.build());
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		super.render(guiGraphics, mouseX, mouseY, partialTick);

		final int panelWidth = Math.min(width - 20, 184);
		final int startX = 10;
		int y = 22;

		guiGraphics.drawCenteredString(font, title, startX + panelWidth / 2, y, 0xFFFFFF);
		y += 28;
		guiGraphics.drawString(font, Component.translatable("options.msd.catenary_offset_x"), startX, y, 0xC0C0C0, false);
		y += 36;
		guiGraphics.drawString(font, Component.translatable("options.msd.catenary_offset_y"), startX, y, 0xC0C0C0, false);
		y += 36;
		guiGraphics.drawString(font, Component.translatable("options.msd.catenary_offset_z"), startX, y, 0xC0C0C0, false);
		CatenaryRenderer.preview(new CatenaryRenderer.ModelPreview(blockPos,
				parse(offsetXField.getValue(), -1, 1), parse(offsetYField.getValue(), -1, 1),
				parse(offsetZField.getValue(), -1, 1), 0));
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		graphics.fill(0, 0, Math.min(width, 204), height, 0x99000000);
	}

	@Override
	public void removed() {
		CatenaryRenderer.clearPreview();
		super.removed();
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().setScreen(previousScreen);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void saveAndClose() {
		RegistryClient.sendPacketToServer(new MSDPacketUpdateCatenaryNode(
				blockPos,
				parse(offsetXField.getValue(), -1, 1),
				parse(offsetYField.getValue(), -1, 1),
				parse(offsetZField.getValue(), -1, 1)));
		onClose();
	}

	private void addAxis(EditBox editBox, int x, int y, int width) {
		// Preserve exact decimal offsets, but allow the same pixel-by-pixel adjustment as the original editor.
		final int sliderWidth = width - 72;
		final ExtendedSlider slider = addRenderableWidget(new ExtendedSlider(x, y, sliderWidth, 20,
				Component.empty(), Component.literal("/16"), -16, 16, parse(editBox.getValue(), -1, 1) * 16, 1, 0, true) {
			@Override
			protected void applyValue() {
				if (!editBox.isFocused()) editBox.setValue(Double.toString(getValueInt() / 16D));
			}
		});
		editBox.setResponder(value -> {
			if (editBox.isFocused()) slider.setValue(parse(value, -1, 1) * 16);
		});
		editBox.setX(x + sliderWidth + 6);
		editBox.setY(y);
		editBox.setWidth(66);
		editBox.setMaxLength(32);
		addRenderableWidget(editBox);
	}

	private static double parse(String text, double minValue, double maxValue) {
		try {
			final double value = Double.parseDouble(text);
			return Double.isFinite(value) ? Math.max(minValue, Math.min(maxValue, value)) : 0;
		} catch (NumberFormatException ignored) {
			return 0;
		}
	}
}
