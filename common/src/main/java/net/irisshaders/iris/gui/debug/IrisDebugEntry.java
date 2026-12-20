package net.irisshaders.iris.gui.debug;

import net.irisshaders.iris.compat.vividium.VividiumOptionalCompat;
import net.irisshaders.iris.platform.IrisPlatformHelpers;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gui.option.IrisVideoSettings;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.minecraft.client.gui.components.debug.DebugGroup;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

public class IrisDebugEntry implements DebugScreenEntry {
	private static final DebugGroup GROUP = DebugGroup.Builder.titled("Luminium").build();
	public static final DebugGroup GROUP_SHADOW = DebugGroup.Builder.titled("Shadows").build();

	@Override
	public void display(DebugScreenDisplayer debugScreenDisplayer, @Nullable Level level, @Nullable LevelChunk levelChunk,
		@Nullable LevelChunk levelChunk2) {
		debugScreenDisplayer.addFactToGroup(GROUP,
			"Version", f -> f.text(Iris.getFormattedVersion()));

		if (Iris.getIrisConfig().areShadersEnabled()) {
			debugScreenDisplayer.addFactToGroup(GROUP,
				"Shader Pack", fact -> fact.text(Iris.getCurrentPackName() + (Iris.isFallback() ? " (fallback)" : "")));
			Iris.getCurrentPack().ifPresent(pack -> debugScreenDisplayer.addFactToGroup(GROUP,
				"Profile", f -> f.text(pack.getProfileInfo())));
			debugScreenDisplayer.addFactToGroup(GROUP,
				"Color Space", f -> f.text(IrisVideoSettings.colorSpace.name()));
			boolean wasRenderingShadows = ShadowRenderer.ACTIVE;
			ShadowRenderer.ACTIVE = true;
			try {
				if (level != null && IrisPlatformHelpers.getInstance().isModLoaded("vividium")) {
					VividiumOptionalCompat.addShadowChunksDebug(debugScreenDisplayer, GROUP_SHADOW);
				}
			} finally {
				ShadowRenderer.ACTIVE = wasRenderingShadows;
			}
		} else {
			debugScreenDisplayer.addToGroup(GROUP, "Shaders are disabled");
		}

		//messages.add(3, "Direct Buffers: +" + iris$humanReadableByteCountBin(iris$directPool.getMemoryUsed()));

	}
}
