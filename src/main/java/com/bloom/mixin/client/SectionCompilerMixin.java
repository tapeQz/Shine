package com.bloom.mixin.client;

import com.bloom.client.selection.BloomSelection;
import com.bloom.client.selection.BloomSelectionState;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
	@Redirect(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;J)V"
		)
	)
	private void bloom$markSelectedBlock(
		ModelBlockRenderer renderer,
		BlockQuadOutput output,
		float x,
		float y,
		float z,
		BlockAndTintGetter level,
		BlockPos blockPos,
		BlockState blockState,
		BlockStateModel model,
		long seed
	) {
		double strength = BloomSelection.getBlockSourceStrength(blockState);
		BloomSelectionState.noteSectionStrength(blockPos, strength);
		double previous = BloomSelectionState.pushBlockStrength(strength);
		try {
			renderer.tesselateBlock(output, x, y, z, level, blockPos, blockState, model, seed);
		} finally {
			BloomSelectionState.popBlockStrength(previous);
		}
	}

	@Redirect(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"
		)
	)
	private void bloom$markSelectedFluid(
		FluidRenderer renderer,
		BlockAndTintGetter level,
		BlockPos blockPos,
		FluidRenderer.Output output,
		BlockState blockState,
		FluidState fluidState
	) {
		double strength = BloomSelection.getFluidSourceStrength(fluidState);
		BloomSelectionState.noteSectionStrength(blockPos, strength);
		double previous = BloomSelectionState.pushFluidStrength(strength);
		try {
			renderer.tesselate(level, blockPos, output, blockState, fluidState);
		} finally {
			BloomSelectionState.popFluidStrength(previous);
		}
	}
}
