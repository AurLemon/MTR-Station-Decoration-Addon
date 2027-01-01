package top.mcmtr.render;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import org.mtr.block.BlockPIDSBase;
import org.mtr.render.RenderPIDS;
import top.mcmtr.mod.config.Config;

public final class RenderMSDPIDS<T extends BlockPIDSBase.BlockEntityBase> extends RenderPIDS<T> {

	private final float overhang;

	public RenderMSDPIDS(float x, float y, float z, float height, int width, boolean rotate, float padding) {
		super(x, y, z, height, width, rotate, padding);
		overhang = Math.max(0, width - 32) / 32F;
	}

	@Override
	public AABB getRenderBoundingBox(T entity) {
		Direction facing = entity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
		return new AABB(entity.getBlockPos()).expandTowards(facing.getStepX(), 0, facing.getStepZ())
				.inflate(overhang, 0, overhang);
	}

	@Override
	public int getViewDistance() {
		return Config.getYuuniPIDSMaxViewDistance();
	}
}
