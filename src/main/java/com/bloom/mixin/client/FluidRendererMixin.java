package com.bloom.mixin.client;

import com.bloom.client.selection.BloomSelectionState;
import com.bloom.client.selection.BloomSourceEncoding;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(FluidRenderer.class)
public abstract class FluidRendererMixin {
	@Redirect(
		method = "tesselate",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/FluidRenderer;getLightCoords(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;)I"
		)
	)
	private int bloom$encodeFluidSourceStrength(FluidRenderer renderer, BlockAndTintGetter level, BlockPos blockPos) {
		int lower = LightCoordsUtil.getLightCoords(level, blockPos);
		int upper = LightCoordsUtil.getLightCoords(level, blockPos.above());
		int blockLight = Math.max(lower & 0xFF, upper & 0xFF);
		int skyLight = Math.max(lower >> 16 & 0xFF, upper >> 16 & 0xFF);
		int vanilla = blockLight | (skyLight << 16);
		return BloomSourceEncoding.encodePackedLight(vanilla, BloomSelectionState.getFluidStrength());
	}
}
