package com.bloom.client.render;

import com.bloom.BloomMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderPassRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import java.util.Optional;
import java.util.OptionalDouble;

public final class BloomSourceRenderer {
	public static final Identifier SOURCE_TARGET_ID = Identifier.fromNamespaceAndPath(BloomMod.MOD_ID, "source");
	private static final Identifier BLOOM_TERRAIN_SHADER_ID = Identifier.fromNamespaceAndPath(BloomMod.MOD_ID, "core/bloom_terrain_source");
	private static final Identifier BLOOM_TERRAIN_SOLID_PIPELINE_ID = Identifier.fromNamespaceAndPath(BloomMod.MOD_ID, "pipeline/bloom_terrain_solid");
	private static final Identifier BLOOM_TERRAIN_CUTOUT_PIPELINE_ID = Identifier.fromNamespaceAndPath(BloomMod.MOD_ID, "pipeline/bloom_terrain_cutout");
	private static final Identifier BLOOM_TERRAIN_TRANSLUCENT_PIPELINE_ID = Identifier.fromNamespaceAndPath(BloomMod.MOD_ID, "pipeline/bloom_terrain_translucent");
	private static final float INTERNAL_POST_SCALE = 0.5f;
	private static final int DYNAMIC_TRANSFORMS_BLOCK_SIZE = 208;
	private static final RenderPipeline BLOOM_TERRAIN_SOLID_PIPELINE = buildTerrainSourcePipeline(BLOOM_TERRAIN_SOLID_PIPELINE_ID, false, false);
	private static final RenderPipeline BLOOM_TERRAIN_CUTOUT_PIPELINE = buildTerrainSourcePipeline(BLOOM_TERRAIN_CUTOUT_PIPELINE_ID, true, false);
	private static final RenderPipeline BLOOM_TERRAIN_TRANSLUCENT_PIPELINE = buildTerrainSourcePipeline(BLOOM_TERRAIN_TRANSLUCENT_PIPELINE_ID, true, true);

	private static GpuTexture bloomAttachmentTexture;
	private static GpuTextureView bloomAttachmentView;
	private static GpuTexture bloomDepthTexture;
	private static GpuTextureView bloomDepthView;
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
		if (bloomDepthView != null) {
			bloomDepthView.close();
			bloomDepthView = null;
		}
		if (bloomDepthTexture != null) {
			bloomDepthTexture.close();
			bloomDepthTexture = null;
		}
		sourceTarget = null;
		preparedThisFrame = false;
	}

	public static void prepareSource(LevelRenderPassRenderContext context) {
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

	public static void captureOpaqueTerrain(LevelRenderPassRenderContext context) {
		if (!preparedThisFrame || bloomAttachmentView == null) {
			return;
		}

		Minecraft minecraft = Minecraft.getInstance();
		RenderTarget mainTarget = minecraft.gameRenderer.mainRenderTarget();
		GpuTextureView depthView = bloomDepthView;
		if (depthView == null) {
			return;
		}

		LevelRenderer levelRenderer = context.levelRenderer();
		SectionRenderDispatcher dispatcher = levelRenderer.sectionRenderDispatcher();

		RenderPassLayout layout = RenderPassLayout.simple("shine_bloom_source", GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
		CompiledRenderPipeline solidPipeline = RenderSystem.getCompiledPipeline(BLOOM_TERRAIN_SOLID_PIPELINE, layout.subpass(0));
		CompiledRenderPipeline cutoutPipeline = RenderSystem.getCompiledPipeline(BLOOM_TERRAIN_CUTOUT_PIPELINE, layout.subpass(0));
		CompiledRenderPipeline translucentPipeline = RenderSystem.getCompiledPipeline(BLOOM_TERRAIN_TRANSLUCENT_PIPELINE, layout.subpass(0));

		CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
		try (
			RenderPass renderPass = encoder.createRenderPass(
				() -> "shine_bloom_source",
				layout,
				bloomAttachmentView,
				Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)),
				depthView,
				OptionalDouble.of(1.0)
			)
		) {
			RenderSystem.bindDefaultUniforms(renderPass);
			renderPass.setUniform(
				"Sampler0",
				minecraft.getAtlasManager().getAtlasOrThrow(TextureAtlas.LOCATION_BLOCKS).getTexture().textureView(),
				RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST)
			);
			renderPass.setUniform(
				"Sampler2",
				minecraft.gameRenderer.levelLightmap(),
				RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
			);

			GpuBuffer sectionTransforms = null;
			GpuBufferSlice.MappedView sectionTransformsMapped = null;
			try {
				var sections = levelRenderer.visibleSections();
				sectionTransforms = RenderSystem.getDevice()
					.createBuffer(
						() -> "Shine bloom section transforms",
						GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE,
						(long) sections.size() * DYNAMIC_TRANSFORMS_BLOCK_SIZE
					);
				sectionTransformsMapped = sectionTransforms.map(false, true);
				java.nio.ByteBuffer data = sectionTransformsMapped.data();
				Matrix4f modelView = RenderSystem.getModelViewMatrixCopy();
				Matrix4f identity = new Matrix4f();
				Vec3 camera = minecraft.gameRenderer.mainCamera().position();

				for (int i = 0; i < sections.size(); i++) {
					var section = sections.get(i);
					SectionMesh mesh = section.getSectionMesh();
					if (!(mesh instanceof CompiledSectionMesh)) {
						continue;
					}
					if (com.bloom.client.selection.BloomSelectionState.getSectionMaxStrength(section.getSectionNode()) <= 1.0E-4) {
						continue;
					}

					data.position(i * DYNAMIC_TRANSFORMS_BLOCK_SIZE);
					com.mojang.blaze3d.buffers.Std140Builder builder = com.mojang.blaze3d.buffers.Std140Builder.intoBuffer(data);
					builder.putMat4f(modelView);
					builder.putMat4f(identity);
					builder.putVec4(1.0F, 1.0F, 1.0F, 1.0F);
					var origin = section.getRenderOrigin();
					builder.putVec3(origin.getX() - (float) camera.x, origin.getY() - (float) camera.y, origin.getZ() - (float) camera.z);
					builder.putInt(0);

					for (ChunkSectionLayer layer : new ChunkSectionLayer[] { ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT, ChunkSectionLayer.TRANSLUCENT }) {
						SectionMesh.SectionDraw draw = mesh.getSectionDraw(layer);
						if (draw == null) {
							continue;
						}
						SectionRenderDispatcher.RenderSectionBufferSlice slice = dispatcher.getRenderSectionSlice(mesh, layer);
						if (slice == null) {
							continue;
						}

						renderPass.setPipeline(
							layer == ChunkSectionLayer.SOLID ? solidPipeline : layer == ChunkSectionLayer.CUTOUT ? cutoutPipeline : translucentPipeline
						);
						renderPass.setVertexBuffer(
							0,
							slice.vertexBuffer().slice(slice.vertexBufferOffset(), slice.vertexBuffer().size() - slice.vertexBufferOffset())
						);
						renderPass.setIndexBuffer(slice.indexBuffer(), draw.indexType());
						renderPass.setUniform("DynamicTransforms", sectionTransforms.slice((long) i * DYNAMIC_TRANSFORMS_BLOCK_SIZE, DYNAMIC_TRANSFORMS_BLOCK_SIZE));
						renderPass.drawIndexed(draw.indexCount(), 1, (int) (slice.indexBufferOffset() / draw.indexType().bytes), 0, 0);
					}
				}
			} finally {
				if (sectionTransformsMapped != null) {
					sectionTransformsMapped.close();
				}
				if (sectionTransforms != null) {
					sectionTransforms.close();
				}
			}
		}
	}

	public static int getInternalRenderWidth(int mainWidth) {
		return getScaledDimension(mainWidth);
	}

	public static int getInternalRenderHeight(int mainHeight) {
		return getScaledDimension(mainHeight);
	}

	private static boolean ensureAttachment(int width, int height) {
		int scaledWidth = getScaledDimension(width);
		int scaledHeight = getScaledDimension(height);
		if (bloomAttachmentTexture != null && bloomAttachmentTexture.getWidth(0) == scaledWidth && bloomAttachmentTexture.getHeight(0) == scaledHeight) {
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
		if (bloomDepthView != null) {
			bloomDepthView.close();
			bloomDepthView = null;
		}
		if (bloomDepthTexture != null) {
			bloomDepthTexture.close();
			bloomDepthTexture = null;
		}

		bloomAttachmentTexture = RenderSystem.getDevice().createTexture(
			() -> "Shine bloom attachment",
			GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING,
			GpuFormat.RGBA8_UNORM,
			scaledWidth,
			scaledHeight,
			1,
			1
		);
		bloomAttachmentView = RenderSystem.getDevice().createTextureView(bloomAttachmentTexture);
		bloomDepthTexture = RenderSystem.getDevice().createTexture(
			() -> "Shine bloom depth",
			GpuTexture.USAGE_RENDER_ATTACHMENT,
			GpuFormat.D32_FLOAT,
			scaledWidth,
			scaledHeight,
			1,
			1
		);
		bloomDepthView = RenderSystem.getDevice().createTextureView(bloomDepthTexture);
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

	private static RenderPipeline buildTerrainSourcePipeline(Identifier location, boolean cutout, boolean translucent) {
		RenderPipeline.Builder builder = RenderPipeline.builder()
			.withLocation(location)
			.withVertexShader(BLOOM_TERRAIN_SHADER_ID)
			.withFragmentShader(BLOOM_TERRAIN_SHADER_ID)
			.withBindGroupLayout(BindGroupLayouts.GLOBALS)
			.withBindGroupLayout(BindGroupLayouts.PROJECTION)
			.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
			.withBindGroupLayout(BindGroupLayouts.FOG)
			.withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
			.withVertexBinding(0, DefaultVertexFormat.BLOCK)
			.withPrimitiveTopology(PrimitiveTopology.QUADS)
			.withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
			.withColorTargetState(
				translucent ? new ColorTargetState(java.util.Optional.of(com.mojang.renderpearl.api.pipeline.BlendFunction.TRANSLUCENT), ColorTargetState.WRITE_COLOR) : ColorTargetState.DEFAULT
			);
		if (cutout) {
			builder.withShaderDefine("ALPHA_CUTOUT", 0.5F);
		}
		return builder.build();
	}

	private static final class AttachedBloomRenderTarget extends RenderTarget {
		private AttachedBloomRenderTarget() {
			super("Shine Bloom Source", GpuFormat.RGBA8_UNORM, null);
		}

		private void setAttachment(RenderTarget mainTarget, GpuTexture texture, GpuTextureView textureView) {
			this.width = getScaledDimension(mainTarget.width);
			this.height = getScaledDimension(mainTarget.height);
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
