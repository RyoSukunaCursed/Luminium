package net.irisshaders.iris.mixin.vertices.block_rendering;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.irisshaders.iris.shadows.ShadowRenderingState;
import net.irisshaders.iris.vertices.IrisVertexFormats;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ensures the global chunk vertex {@code UberGpuBuffer} aligns every section allocation to the
 * least common multiple of vanilla {@link DefaultVertexFormat#BLOCK} (28 bytes in 26.1) and
 * {@link IrisVertexFormats#TERRAIN} (52 bytes), so {@code slice.vertexBufferOffset() / vertexSize}
 * is always an exact integer whether shaders are enabled, disabled, or toggled mid-world.
 *
 * Also prevents the shadow pass's {@code prepareChunkRenders()} from triggering a mid-frame
 * {@code uploadGlobalGeomBuffersToGPU()} resize/reallocation after {@code extractLevel()} has
 * already captured {@code UberGpuBuffer} offsets for the main pass.
 */
@Mixin(SectionRenderDispatcher.class)
public class MixinSectionRenderDispatcher {
	@Redirect(
		method = "lambda$new$0",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexFormat;getVertexSize()I")
	)
	private static int iris$alignUberBufferForBothFormats(VertexFormat format) {
		int vanillaSize = DefaultVertexFormat.BLOCK.getVertexSize();
		int irisSize = IrisVertexFormats.TERRAIN.getVertexSize();
		return iris$lcm(vanillaSize, irisSize);
	}

	@Inject(method = "uploadGlobalGeomBuffersToGPU", at = @At("HEAD"), cancellable = true)
	private void iris$skipMidFrameUploadDuringShadows(CallbackInfo ci) {
		if (ShadowRenderingState.areShadowsCurrentlyBeingRendered()) {
			ci.cancel();
		}
	}

	@Unique
	private static int iris$lcm(int a, int b) {
		int x = a;
		int y = b;
		while (y != 0) {
			int t = y;
			y = x % y;
			x = t;
		}
		return (a / x) * b;
	}
}
