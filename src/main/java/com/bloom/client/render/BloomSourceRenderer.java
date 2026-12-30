package com.bloom.client.render;

import com.bloom.BloomMod;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelTerrainRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.joml.Vector4f;

public final class BloomSourceRenderer {
	public static final Identifier SOURCE_TARGET_ID = Identifier.fromNamespaceAndPath(BloomMod.MOD_ID, "source");
	private static final float INTERNAL_POST_SCALE = 0.5f;

	private static GpuTexture bloomAttachmentTexture;
	private static GpuTextureView bloomAttachmentView;
	private static AttachedBloomRenderTarget sourceTarget;
	private static boolean preparedThisFrame;

	private BloomSourceRenderer() {
	}

	public static void reset() {
		if (bloomAttachmentView != null) {
			bloomAttachmentView.close();
			bloomAttachmentView = null;
		}
		if (bloomAttachmentTexture != null) {
			bloomAttachmentTexture.close();
			bloomAttachmentTexture = null;
		}
		sourceTarget = null;
		preparedThisFrame = false;
	}

	public static void prepareSource(LevelTerrainRenderContext context) {
		preparedThisFrame = false;
		Minecraft minecraft = Minecraft.getInstance();
		RenderTarget mainTarget = minecraft.gameRenderer.mainRenderTarget();
		if (mainTarget == null || mainTarget.width <= 0 || mainTarget.height <= 0) {
			return;
		}
		if (!ensureAttachment(mainTarget.width, mainTarget.height)) {
			return;
		}

		clearAttachment();
		if (sourceTarget == null) {
			sourceTarget = new AttachedBloomRenderTarget();
		}
		sourceTarget.setAttachment(mainTarget, bloomAttachmentTexture, bloomAttachmentView);
		preparedThisFrame = true;
	}

	public static RenderTarget getSourceTarget() {
		return preparedThisFrame ? sourceTarget : null;
	}

	public static boolean hasPreparedSourceThisFrame() {
		return preparedThisFrame && sourceTarget != null;
	}

	public static int getInternalRenderWidth(int mainWidth) {
		return getScaledDimension(mainWidth);
	}

	public static int getInternalRenderHeight(int mainHeight) {
		return getScaledDimension(mainHeight);
	}

	private static boolean ensureAttachment(int width, int height) {
		if (bloomAttachmentTexture != null && bloomAttachmentTexture.getWidth(0) == width && bloomAttachmentTexture.getHeight(0) == height) {
			return true;
		}

		if (bloomAttachmentView != null) {
			bloomAttachmentView.close();
			bloomAttachmentView = null;
		}
		if (bloomAttachmentTexture != null) {
			bloomAttachmentTexture.close();
			bloomAttachmentTexture = null;
		}

		bloomAttachmentTexture = RenderSystem.getDevice().createTexture(
			() -> "Shine bloom attachment",
			GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
			GpuFormat.RGBA8_UNORM,
			width,
			height,
			1,
			1
		);
		bloomAttachmentView = RenderSystem.getDevice().createTextureView(bloomAttachmentTexture);
		return true;
	}

	private static void clearAttachment() {
		if (bloomAttachmentTexture == null) {
			return;
		}

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		encoder.clearColorTexture(bloomAttachmentTexture, new Vector4f(0.0F, 0.0F, 0.0F, 0.0F));
	}

	private static int getScaledDimension(int size) {
		return Math.max(1, Math.round(size * INTERNAL_POST_SCALE));
	}

	private static final class AttachedBloomRenderTarget extends RenderTarget {
		private AttachedBloomRenderTarget() {
			super("Shine Bloom Source", GpuFormat.RGBA8_UNORM, null);
		}

		private void setAttachment(RenderTarget mainTarget, GpuTexture texture, GpuTextureView textureView) {
			this.width = mainTarget.width;
			this.height = mainTarget.height;
			this.colorTexture = texture;
			this.colorTextureView = textureView;
			this.depthTexture = null;
			this.depthTextureView = null;
		}

		@Override
		public void resize(int width, int height) {
			this.width = width;
			this.height = height;
		}

		@Override
		public void destroyBuffers() {
		}

		@Override
		public void createBuffers(int width, int height) {
			this.width = width;
			this.height = height;
		}

		@Override
		public void copyDepthFrom(RenderTarget renderTarget) {
		}

		@Override
		public void blitAndBlendToTexture(GpuTextureView textureView) {
		}
	}
}
