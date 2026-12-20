package net.irisshaders.iris.vertices.sodium.terrain;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

public interface IrisChunkVertexType {
	IrisChunkVertexType COMPACT = () -> DefaultVertexFormat.BLOCK;

	VertexFormat getVertexFormat();
}
