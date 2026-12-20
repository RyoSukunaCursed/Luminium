package net.irisshaders.iris.compat.vividium;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.irisshaders.iris.vertices.IrisVertexFormats;
import net.irisshaders.iris.vertices.sodium.EntityToTerrainVertexSerializer;
import net.irisshaders.iris.vertices.sodium.GlyphExtVertexSerializer;
import net.irisshaders.iris.vertices.sodium.IrisEntityToTerrainVertexSerializer;
import net.irisshaders.iris.vertices.sodium.ModelToEntityVertexSerializer;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.embeddedt.embeddium.api.render.texture.SpriteUtil;
import org.embeddedt.embeddium.api.vertex.serializer.VertexSerializerRegistry;
import org.embeddedt.embeddium.impl.Embeddium;
import org.embeddedt.embeddium.impl.gui.EmbeddiumOptions;
import org.embeddedt.embeddium.impl.render.EmbeddiumWorldRenderer;
import org.lwjgl.sdl.SDLMessageBox;

import java.io.IOException;

/**
 * Lazy-loaded bridge for optional Vividium integration.
 * Only classloaded when {@code IrisPlatformHelpers.getInstance().isModLoaded("vividium")} is true.
 */
public final class VividiumOptionalCompat {
	private VividiumOptionalCompat() {
	}

	public static void registerVertexSerializers() {
		VertexSerializerRegistry.instance()
			.registerSerializer(DefaultVertexFormat.ENTITY, IrisVertexFormats.TERRAIN, new EntityToTerrainVertexSerializer());
		VertexSerializerRegistry.instance()
			.registerSerializer(IrisVertexFormats.ENTITY, IrisVertexFormats.TERRAIN, new IrisEntityToTerrainVertexSerializer());
		VertexSerializerRegistry.instance()
			.registerSerializer(DefaultVertexFormat.POSITION_TEX_LIGHTMAP_COLOR, IrisVertexFormats.GLYPH, new GlyphExtVertexSerializer());
		VertexSerializerRegistry.instance()
			.registerSerializer(DefaultVertexFormat.ENTITY, IrisVertexFormats.ENTITY, new ModelToEntityVertexSerializer());
	}

	public static void disableNoErrorGLContextIfNeeded() {
		if (Embeddium.options().performance.useNoErrorGLContext) {
			SDLMessageBox.SDL_ShowSimpleMessageBox(SDLMessageBox.SDL_MESSAGEBOX_WARNING, "Luminium",
				"Due to a configuration issue, Luminium may crash on this launch. This has been fixed automatically for the next launch.",
				0L);
			Embeddium.options().performance.useNoErrorGLContext = false;
			try {
				EmbeddiumOptions.writeToDisk(Embeddium.options());
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
		}
	}

	public static void addShadowChunksDebug(DebugScreenDisplayer displayer, DebugGroup group) {
		var swr = EmbeddiumWorldRenderer.instanceNullable();
		if (swr != null) {
			displayer.addFactToGroup(group, "Chunks", f -> f.text(swr.getChunksDebugString()));
		}
	}

	public static void markSpriteActive(TextureAtlasSprite sprite) {
		SpriteUtil.markSpriteActive(sprite);
	}
}
