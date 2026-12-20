package net.irisshaders.iris.vertices;

import com.mojang.blaze3d.vertex.BufferBuilder;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

public final class SectionCompilerBlockContext {
	public static final ThreadLocal<SectionCompilerBlockContext> THREAD_LOCAL = ThreadLocal.withInitial(SectionCompilerBlockContext::new);

	public final BufferBuilder[] activeBuilders = new BufferBuilder[ChunkSectionLayer.values().length];
	public int activeBuilderCount;
	public Object2IntMap<BlockState> blockStateIds;
	public boolean active;
	public int blockId;
	public byte renderType;
	public byte lightEmission;
	public int localX;
	public int localY;
	public int localZ;

	public void reset() {
		Arrays.fill(activeBuilders, 0, activeBuilderCount, null);
		activeBuilderCount = 0;
		blockStateIds = null;
		active = false;
	}

	public void registerBuilder(BufferBuilder builder) {
		for (int i = 0; i < activeBuilderCount; i++) {
			if (activeBuilders[i] == builder) {
				return;
			}
		}
		if (activeBuilderCount < activeBuilders.length) {
			activeBuilders[activeBuilderCount++] = builder;
		}
	}
}
