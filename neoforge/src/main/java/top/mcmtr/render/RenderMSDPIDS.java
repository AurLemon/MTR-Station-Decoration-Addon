package top.mcmtr.render;

import org.mtr.block.BlockPIDSBase;
import org.mtr.render.RenderPIDS;
import top.mcmtr.mod.config.Config;

public final class RenderMSDPIDS<T extends BlockPIDSBase.BlockEntityBase> extends RenderPIDS<T> {

	public RenderMSDPIDS(float x, float y, float z, float height, int width, boolean rotate, float padding) {
		super(x, y, z, height, width, rotate, padding);
	}

	@Override
	public int getViewDistance() {
		return Config.getYuuniPIDSMaxViewDistance();
	}
}
