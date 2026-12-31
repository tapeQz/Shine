package com.bloom.mixin.client;

import com.bloom.client.selection.BloomSelectionState;
import com.bloom.client.selection.BloomSourceEncoding;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockModelLighter.class)
public abstract class BlockModelLighterMixin {
	@Inject(method = "prepareQuadAmbientOcclusion", at = @At("RETURN"))
	private void bloom$encodeAmbientOcclusion(
		BlockAndTintGetter level,
		BlockState blockState,
		BlockPos blockPos,
		BakedQuad quad,
		QuadInstance quadInstance,
		CallbackInfo ci
	) {
		bloom$encodeSourceStrength(quadInstance);
	}

	@Inject(method = "prepareQuadFlat", at = @At("RETURN"))
	private void bloom$encodeFlat(
		BlockAndTintGetter level,
		BlockState blockState,
		BlockPos blockPos,
		int tintIndex,
		BakedQuad quad,
		QuadInstance quadInstance,
		CallbackInfo ci
	) {
		bloom$encodeSourceStrength(quadInstance);
	}

	private static void bloom$encodeSourceStrength(QuadInstance quadInstance) {
		double sourceStrength = BloomSelectionState.getBlockStrength();
		for (int i = 0; i < 4; i++) {
			quadInstance.setLightCoords(i, BloomSourceEncoding.encodePackedLight(quadInstance.getLightCoords(i), sourceStrength));
		}
	}
}
