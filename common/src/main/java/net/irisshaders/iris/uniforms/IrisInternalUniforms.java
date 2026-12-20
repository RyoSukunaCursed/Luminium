package net.irisshaders.iris.uniforms;

import net.irisshaders.iris.compat.vividium.VividiumBridge;
import net.minecraft.client.renderer.fog.FogData;
import net.irisshaders.iris.compat.dh.DHCompat;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.shadows.ShadowMatrices;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import static net.irisshaders.iris.gl.uniform.UniformUpdateFrequency.PER_FRAME;

/**
 * Internal Iris uniforms that are not directly accessible by shaders.
 */
public class IrisInternalUniforms {
	private static final Vector4f ONE = new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);

	public static void addFrameUniforms(UniformHolder uniforms) {
		uniforms.uniform4f(PER_FRAME, "iris_FogColor", () -> {
			FogData fog = VividiumBridge.getFogData();

			if (fog == null || fog.color == null)
				return ONE;
			return new Vector4f(fog.color.x, fog.color.y, fog.color.z, fog.color.w);
		});

		uniforms.uniform1f(PER_FRAME, "iris_FogStart",
			() -> VividiumBridge.getFogData().environmentalStart);
		uniforms.uniform1f(PER_FRAME, "iris_FogEnd",
			() -> VividiumBridge.getFogData().environmentalEnd);

		uniforms.uniform1f(PER_FRAME, "iris_FogDensity", () -> {
			// ensure that the minimum value is 0.0
			return Math.max(0.0F, CapturedRenderingState.INSTANCE.getFogDensity());
		});

		uniforms.uniform1b(PER_FRAME, "iris_FogIsExp2", () -> {
			// ensure that the minimum value is 0.0
			return CapturedRenderingState.INSTANCE.getFogDensity() >= 0.0f;
		});
	}

	public static void addOtherUniforms(UniformHolder uniforms, FrameUpdateNotifier updateNotifier, PackDirectives directives) {
		uniforms.uniformMatrix3(PER_FRAME, "iris_DefaultNormalMat", () -> {
			return CapturedRenderingState.INSTANCE.getGbufferModelView().invert(new Matrix4f()).transpose3x3(new Matrix3f());
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_DefaultProjectionMatrixInverse", () -> {
			return CapturedRenderingState.INSTANCE.getGbufferProjection().invert(new Matrix4f());
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_DefaultModelViewMatrixInverse", () -> {
			return CapturedRenderingState.INSTANCE.getGbufferModelView().invert(new Matrix4f());
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_ShadowModelViewMatrixInverse", () -> {
			return new Matrix4f(
				ShadowRenderer.createShadowModelView(directives.getSunPathRotation(), directives.getShadowDirectives().getIntervalSize(),
						Mth.equal(directives.getShadowDirectives().getNearPlane(),
							-1.0f) ? -DHCompat.getRenderDistance() * 16 : directives.getShadowDirectives().getNearPlane(),
						Mth.equal(directives.getShadowDirectives().getFarPlane(),
							-1.0f) ? DHCompat.getRenderDistance() * 16 : directives.getShadowDirectives().getFarPlane()).last()
					.pose()).invert();
		});

		uniforms.uniformMatrix(PER_FRAME, "iris_ShadowProjectionMatrixInverse", () -> {
			return ShadowMatrices.createOrthoMatrix(directives.getShadowDirectives().getDistance(),
				Mth.equal(directives.getShadowDirectives().getNearPlane(),
					-1.0f) ? -DHCompat.getRenderDistance() * 16 : directives.getShadowDirectives().getNearPlane(),
				Mth.equal(directives.getShadowDirectives().getFarPlane(),
					-1.0f) ? DHCompat.getRenderDistance() * 16 : directives.getShadowDirectives().getFarPlane()).invert();
		});
	}
}
