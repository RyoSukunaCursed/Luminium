package net.irisshaders.iris.compat.vividium;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.fog.FogData;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class VividiumBridge {
	private static final FogData EMPTY_FOG = new FogData();
	private static final Matrix4f IDENTITY = new Matrix4f();

	static {
		EMPTY_FOG.color = new Vector4f(1.0f, 1.0f, 1.0f, 1.0f);
	}

	private VividiumBridge() {
	}

	public static FogData getFogData() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.gameRenderer != null && mc.gameRenderer.gameRenderState() != null
			&& mc.gameRenderer.gameRenderState().levelRenderState != null
			&& mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState != null
			&& mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData != null) {
			return mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData;
		}
		return EMPTY_FOG;
	}

	public static Matrix4f getProjectionMatrix() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.gameRenderer != null && mc.gameRenderer.gameRenderState() != null
			&& mc.gameRenderer.gameRenderState().levelRenderState != null
			&& mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState != null
			&& mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.projectionMatrix != null) {
			return mc.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.projectionMatrix;
		}
		return IDENTITY;
	}
}
