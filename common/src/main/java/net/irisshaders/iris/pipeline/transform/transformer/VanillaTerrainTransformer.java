package net.irisshaders.iris.pipeline.transform.transformer;

import io.github.douira.glsl_transformer.ast.node.Identifier;
import io.github.douira.glsl_transformer.ast.node.TranslationUnit;
import io.github.douira.glsl_transformer.ast.node.abstract_node.ASTNode;
import io.github.douira.glsl_transformer.ast.node.declaration.DeclarationMember;
import io.github.douira.glsl_transformer.ast.node.declaration.TypeAndInitDeclaration;
import io.github.douira.glsl_transformer.ast.node.external_declaration.DeclarationExternalDeclaration;
import io.github.douira.glsl_transformer.ast.node.external_declaration.ExternalDeclaration;
import io.github.douira.glsl_transformer.ast.node.type.qualifier.StorageQualifier.StorageType;
import io.github.douira.glsl_transformer.ast.node.type.specifier.BuiltinNumericTypeSpecifier;
import io.github.douira.glsl_transformer.ast.query.Root;
import io.github.douira.glsl_transformer.ast.query.match.AutoHintedMatcher;
import io.github.douira.glsl_transformer.ast.transform.ASTInjectionPoint;
import io.github.douira.glsl_transformer.ast.transform.ASTParser;
import io.github.douira.glsl_transformer.parser.ParseShape;
import io.github.douira.glsl_transformer.util.Type;
import net.irisshaders.iris.gl.shader.ShaderType;
import net.irisshaders.iris.pipeline.transform.parameter.VanillaParameters;

import java.util.List;

import static net.irisshaders.iris.pipeline.transform.transformer.CommonTransformer.addIfNotExists;

/**
 * Transforms Iris/OptiFine terrain shaders to read directly from Minecraft 26.4.1's
 * pull-model RenderPearl terrain buffers ({@code usamplerBuffer TerrainVertexBuffer},
 * {@code TerrainUniform}, and either {@code CHUNK_DATA_INSTANCED} vertex inputs for
 * multi-draw indirect or the {@code ChunkSection} UBO for separate draws).
 *
 * Works identically on both Vulkan and OpenGL, standalone or alongside Vividium.
 */
public final class VanillaTerrainTransformer {
	private static final AutoHintedMatcher<ExternalDeclaration> modelViewMatrixDecl = new AutoHintedMatcher<>("uniform mat4 modelViewMatrix;",
		ParseShape.EXTERNAL_DECLARATION);
	private static final AutoHintedMatcher<ExternalDeclaration> projectionMatrixDecl = new AutoHintedMatcher<>("uniform mat4 projectionMatrix;",
		ParseShape.EXTERNAL_DECLARATION);
	private static final AutoHintedMatcher<ExternalDeclaration> normalMatrixDecl = new AutoHintedMatcher<>("uniform mat3 normalMatrix;",
		ParseShape.EXTERNAL_DECLARATION);
	private static final AutoHintedMatcher<ExternalDeclaration> chunkOffsetDecl = new AutoHintedMatcher<>("uniform vec3 chunkOffset;",
		ParseShape.EXTERNAL_DECLARATION);

	private static final String[] TERRAIN_STATE_DECLS = new String[]{
		"vec3 iris_vtPos;",
		"vec4 iris_vtColor;",
		"vec2 iris_vtUV0;",
		"ivec2 iris_vtUV2;",
		"vec3 iris_vtNormal;",
		"vec4 iris_vtTangent;",
		"vec2 iris_vtMidTexCoord;",
		"vec3 iris_vtMidBlock;"
	};

	private static final String[] TERRAIN_DECODE_FUNCTIONS = new String[]{
		"""
		vec3 iris_vtUnpackPos(int packed) {
		    return vec3((packed & 0xFF) - 7, ((packed >> 8) & 0xFF) - 7, ((packed >> 16) & 0xFF) - 7) / 15.0;
		}
		""",
		"""
		vec4 iris_vtUnpackUnorm(uint packed) {
		    return vec4((packed & 0xFFu), ((packed >> 8u) & 0xFFu), ((packed >> 16u) & 0xFFu), ((packed >> 24u) & 0xFFu)) / 255.0;
		}
		""",
		"""
		void iris_vtDecodeCorner(vec3 basePos, int bakedBase, int cornerID, out vec3 pos, out vec2 uv0) {
		    int bakedIdx = bakedBase + cornerID * 2;
		    vec4 bakedPacked1 = uintBitsToFloat(texelFetch(TerrainVertexBuffer, bakedIdx));
		    float uv0V = uintBitsToFloat(texelFetch(TerrainVertexBuffer, bakedIdx + 1).r);
		    pos = basePos + bakedPacked1.xyz;
		    uv0 = vec2(bakedPacked1.w, uv0V);
		}
		""",
		"""
		void iris_vanillaTerrainInit() {
		    int faceID = gl_VertexID >> 2;
		    int cornerID = gl_VertexID & 3;
		    int startOffset = BufferStartOffsets.x + faceID * 2;
		    uvec4 packedData1 = texelFetch(TerrainVertexBuffer, startOffset);
		    uvec4 packedData2 = texelFetch(TerrainVertexBuffer, startOffset + 1);

		    vec3 basePos = iris_vtUnpackPos(int(packedData1.x));
		    uint colorPacked = packedData1.y;
		    uint brightnessPacked = packedData1.z;
		    uint brightnessUint = (brightnessPacked >> (8u * uint(cornerID))) & 0xFFu;
		    float brightness = float(brightnessUint) / 255.0;

		    uint lightCoordUint = ((cornerID >> 1) == 1) ? packedData2.r : packedData1.w;
		    lightCoordUint = (lightCoordUint >> (16u * (uint(cornerID) & 1u))) & 0xFFFFu;

		    int bakedBase = BufferStartOffsets.y + (int(packedData2.y) * 8);
		    vec3 p0, p1, p2, p3;
		    vec2 t0, t1, t2, t3;
		    iris_vtDecodeCorner(basePos, bakedBase, 0, p0, t0);
		    iris_vtDecodeCorner(basePos, bakedBase, 1, p1, t1);
		    iris_vtDecodeCorner(basePos, bakedBase, 2, p2, t2);
		    iris_vtDecodeCorner(basePos, bakedBase, 3, p3, t3);

		    vec3 localPos = (cornerID == 0) ? p0 : (cornerID == 1) ? p1 : (cornerID == 2) ? p2 : p3;
		    vec2 localUV = (cornerID == 0) ? t0 : (cornerID == 1) ? t1 : (cornerID == 2) ? t2 : t3;

		    iris_vtPos = localPos + vec3(ChunkPosition - iris_globalInfo.CameraBlockPos) + iris_globalInfo.CameraOffset;
		    iris_vtColor = vec4(iris_vtUnpackUnorm(colorPacked).yzw * brightness, 1.0);
		    iris_vtUV0 = localUV;
		    iris_vtUV2 = ivec2(int(lightCoordUint & 0xFFu), int((lightCoordUint >> 8u) & 0xFFu));
		    iris_vtMidTexCoord = (t0 + t1 + t2 + t3) * 0.25;

		    vec3 e1 = p1 - p0;
		    vec3 e2 = p2 - p0;
		    vec3 n = cross(e1, e2);
		    float nLen = length(n);
		    if (nLen <= 1e-6) {
		        n = cross(p2 - p0, p3 - p0);
		        nLen = length(n);
		    }
		    iris_vtNormal = (nLen > 1e-6) ? (n / nLen) : vec3(0.0, 1.0, 0.0);

		    vec3 quadCenter = (p0 + p1 + p2 + p3) * 0.25;
		    iris_vtMidBlock = (floor(quadCenter - iris_vtNormal * 0.01) + vec3(0.5) - localPos) * 64.0;

		    vec2 duv1 = t1 - t0;
		    vec2 duv2 = t2 - t0;
		    float det = duv1.x * duv2.y - duv2.x * duv1.y;
		    if (abs(det) > 1e-8) {
		        float invDet = 1.0 / det;
		        vec3 tanVec = (e1 * duv2.y - e2 * duv1.y) * invDet;
		        vec3 bitanVec = (e2 * duv1.x - e1 * duv2.x) * invDet;
		        float tLen = length(tanVec);
		        vec3 tNorm = (tLen > 1e-6) ? (tanVec / tLen) : vec3(1.0, 0.0, 0.0);
		        float handedness = (dot(cross(tNorm, iris_vtNormal), bitanVec) < 0.0) ? -1.0 : 1.0;
		        iris_vtTangent = vec4(tNorm, handedness);
		    } else {
		        vec3 fallbackTan = abs(iris_vtNormal.y) < 0.99 ? normalize(cross(vec3(0.0, 1.0, 0.0), iris_vtNormal)) : vec3(1.0, 0.0, 0.0);
		        iris_vtTangent = vec4(fallbackTan, 1.0);
		    }
		}
		"""
	};

	private VanillaTerrainTransformer() {
	}

	private static void injectSharedUniforms(ASTParser t, TranslationUnit tree, boolean multiDraw, boolean isVertex) {
		tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS,
			"const float mc_chunkFade = -1.0;",
			"""
				layout(std140) uniform iris_Fog {
				    vec4 FogColor;
				    float FogEnvironmentalStart;
				    float FogEnvironmentalEnd;
				    float FogRenderDistanceStart;
				    float FogRenderDistanceEnd;
				    float FogSkyEnd;
				    float FogCloudsEnd;
				} iris_fogP;
				""",
			"struct iris_FogParameters { vec4 color; float density; float start; float end; float scale; };",
			"iris_FogParameters irisInt_Fog = iris_FogParameters(iris_fogP.FogColor, 0.0, iris_fogP.FogEnvironmentalStart, iris_fogP.FogEnvironmentalEnd, 1.0 / (iris_fogP.FogEnvironmentalEnd - iris_fogP.FogEnvironmentalStart));",
			"""
				layout(std140) uniform TerrainUniform {
				    mat4 ModelViewMat;
				    ivec2 TextureSize;
				} iris_transforms;
				""",
			"""
				layout(std140) uniform iris_Projection {
				    mat4 iris_ProjMat;
				};
				""",
			"""
				layout(std140) uniform iris_Globals {
				    ivec3 CameraBlockPos;
				    float GlintAlpha;
				    vec3 CameraOffset;
				    float GameTime;
				    vec2 ScreenSize;
				    int MenuBlurRadius;
				    int UseRgss;
				} iris_globalInfo;
				""");

		if (isVertex) {
			if (multiDraw) {
				tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS,
					"layout(location = 0) in ivec3 ChunkPosition;",
					"layout(location = 1) in float ChunkVisibility;",
					"layout(location = 2) in ivec2 BufferStartOffsets;");
			} else {
				tree.parseAndInjectNode(t, ASTInjectionPoint.BEFORE_DECLARATIONS, """
					layout(std140) uniform ChunkSection {
					    ivec3 ChunkPosition;
					    float ChunkVisibility;
					    ivec2 BufferStartOffsets;
					};
					""");
			}
			tree.parseAndInjectNode(t, ASTInjectionPoint.BEFORE_DECLARATIONS, "uniform usamplerBuffer TerrainVertexBuffer;");
			tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS, TERRAIN_STATE_DECLS);
		}
	}

	/**
	 * Finds and removes a top-level attribute/input declaration for {@code name}, returning its
	 * declared numeric {@link Type} (or {@code defaultType} if undeclared or non-numeric).
	 * Safely handles multi-member declarations without deleting sibling variables or functions.
	 */
	private static Type removeTopLevelDeclaration(Root root, String name, Type defaultType) {
		Type declaredType = defaultType;
		for (Identifier id : List.copyOf(root.identifierIndex.get(name))) {
			if (!(id.getParent() instanceof DeclarationMember member)) {
				continue;
			}
			if (!(member.getParent() instanceof TypeAndInitDeclaration initDeclaration)) {
				continue;
			}
			if (!(initDeclaration.getParent() instanceof DeclarationExternalDeclaration externalDeclaration)) {
				continue;
			}
			if (initDeclaration.getType().getTypeSpecifier() instanceof BuiltinNumericTypeSpecifier numeric) {
				declaredType = numeric.type;
			}
			if (initDeclaration.getMembers().size() == 1) {
				externalDeclaration.detachAndDelete();
			} else {
				member.detachAndDelete();
			}
		}
		return declaredType;
	}

	private static void replaceVertexCustomAttributes(ASTParser t, TranslationUnit tree, Root root, VanillaParameters parameters) {
		int blockId = parameters.waterBlockId;

		if (root.identifierIndex.has("mc_Entity")) {
			Type type = removeTopLevelDeclaration(root, "mc_Entity", Type.F32VEC4);
			String expr = switch (type) {
				case FLOAT32 -> blockId + ".0";
				case INT32 -> Integer.toString(blockId);
				case F32VEC2 -> "vec2(" + blockId + ".0, -1.0)";
				case F32VEC3 -> "vec3(" + blockId + ".0, -1.0, -1.0)";
				case I32VEC2 -> "ivec2(" + blockId + ", -1)";
				case I32VEC3 -> "ivec3(" + blockId + ", -1, -1)";
				case I32VEC4 -> "ivec4(" + blockId + ", -1, -1, -1)";
				default -> "vec4(" + blockId + ".0, -1.0, -1.0, -1.0)";
			};
			root.replaceReferenceExpressions(t, "mc_Entity", expr);
		}

		if (root.identifierIndex.has("at_midBlock")) {
			Type type = removeTopLevelDeclaration(root, "at_midBlock", Type.F32VEC4);
			String expr = switch (type) {
				case FLOAT32 -> "iris_vtMidBlock.x";
				case F32VEC2 -> "iris_vtMidBlock.xy";
				case F32VEC3 -> "iris_vtMidBlock";
				default -> "vec4(iris_vtMidBlock, 0.0)";
			};
			root.replaceReferenceExpressions(t, "at_midBlock", expr);
		}

		if (root.identifierIndex.has("mc_midTexCoord")) {
			Type type = removeTopLevelDeclaration(root, "mc_midTexCoord", Type.F32VEC4);
			String expr = switch (type) {
				case FLOAT32 -> "iris_vtMidTexCoord.x";
				case F32VEC2 -> "iris_vtMidTexCoord";
				case F32VEC3 -> "vec3(iris_vtMidTexCoord, 0.0)";
				default -> "vec4(iris_vtMidTexCoord, 0.0, 1.0)";
			};
			root.replaceReferenceExpressions(t, "mc_midTexCoord", expr);
		}

		if (root.identifierIndex.has("at_tangent")) {
			Type type = removeTopLevelDeclaration(root, "at_tangent", Type.F32VEC4);
			String expr = (type == Type.F32VEC3) ? "iris_vtTangent.xyz" : "iris_vtTangent";
			root.replaceReferenceExpressions(t, "at_tangent", expr);
		}

		if (root.identifierIndex.has("vaMidTexCoord")) {
			removeTopLevelDeclaration(root, "vaMidTexCoord", Type.F32VEC2);
			root.replaceReferenceExpressions(t, "vaMidTexCoord", "iris_vtMidTexCoord");
		}
	}

	private static void injectVertexDecodeAndFtransform(ASTParser t, TranslationUnit tree, Root root) {
		if (root.identifierIndex.has("ftransform")) {
			tree.parseAndInjectNode(t, ASTInjectionPoint.BEFORE_FUNCTIONS,
				"vec4 ftransform() { return gl_ModelViewProjectionMatrix * vec4(iris_vtPos, 1.0); }");
		}
		tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_FUNCTIONS, TERRAIN_DECODE_FUNCTIONS);
		tree.prependMainFunctionBody(t, "iris_vanillaTerrainInit();");
	}

	public static void transformCompatibility(ASTParser t, TranslationUnit tree, Root root, VanillaParameters parameters, boolean multiDraw) {
		CommonTransformer.transform(t, tree, root, parameters, false);

		boolean isVertex = parameters.type.glShaderType == ShaderType.VERTEX;
		injectSharedUniforms(t, tree, multiDraw, isVertex);

		tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS,
			"uniform mat4 iris_LightmapTextureMatrix;",
			"uniform mat3 iris_NormalMat;",
			"uniform mat4 iris_ProjMatInverse;",
			"uniform mat4 iris_ModelViewMatInverse;");

		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix0, "mat4(1.0)");
		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix1, "iris_LightmapTextureMatrix");
		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix2, "iris_LightmapTextureMatrix");
		root.replaceReferenceExpressions(t, "gl_NormalMatrix", "iris_NormalMat");
		root.replaceReferenceExpressions(t, "gl_ModelViewMatrixInverse", "iris_ModelViewMatInverse");
		root.replaceReferenceExpressions(t, "gl_ProjectionMatrixInverse", "iris_ProjMatInverse");
		root.processMatches(t, chunkOffsetDecl, ASTNode::detachAndDelete);
		root.replaceReferenceExpressions(t, "chunkOffset", "vec3(0.0)");

		if (isVertex) {
			root.rename("gl_MultiTexCoord2", "gl_MultiTexCoord1");
			root.replaceReferenceExpressions(t, "gl_MultiTexCoord0", "vec4(iris_vtUV0, 0.0, 1.0)");
			root.replaceReferenceExpressions(t, "gl_MultiTexCoord1", "vec4(vec2(iris_vtUV2), 0.0, 1.0)");
			CommonTransformer.patchMultiTexCoord3(t, tree, root, parameters);
			CommonTransformer.replaceGlMultiTexCoordBounded(t, root, 4, 7);

			root.replaceReferenceExpressions(t, "gl_Color", "iris_vtColor");
			root.replaceReferenceExpressions(t, "gl_Normal", "iris_vtNormal");
			root.replaceReferenceExpressions(t, "gl_Vertex", "vec4(iris_vtPos, 1.0)");

			replaceVertexCustomAttributes(t, tree, root, parameters);
			injectVertexDecodeAndFtransform(t, tree, root);
		}

		root.replaceReferenceExpressions(t, "gl_ModelViewProjectionMatrix", "(gl_ProjectionMatrix * gl_ModelViewMatrix)");
		root.replaceReferenceExpressions(t, "gl_ModelViewMatrix", "iris_transforms.ModelViewMat");
		CommonTransformer.injectForwardZProjection(t, tree);
		root.replaceReferenceExpressions(t, "gl_ProjectionMatrix", "iris_undoRevZ(iris_ProjMat)");
	}

	public static void transformCore(ASTParser t, TranslationUnit tree, Root root, VanillaParameters parameters, boolean multiDraw) {
		CommonTransformer.transform(t, tree, root, parameters, true);

		root.rename("alphaTestRef", "iris_currentAlphaTest");
		root.processMatches(t, modelViewMatrixDecl, ASTNode::detachAndDelete);
		root.processMatches(t, projectionMatrixDecl, ASTNode::detachAndDelete);
		root.processMatches(t, normalMatrixDecl, ASTNode::detachAndDelete);
		root.processMatches(t, chunkOffsetDecl, ASTNode::detachAndDelete);

		boolean isVertex = parameters.type.glShaderType == ShaderType.VERTEX;
		injectSharedUniforms(t, tree, multiDraw, isVertex);

		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix0, "mat4(1.0)");
		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix1, "iris_LightmapTextureMatrix");
		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix2, "iris_LightmapTextureMatrix");
		if (root.identifierIndex.has("iris_LightmapTextureMatrix")) {
			addIfNotExists(root, t, tree, "iris_LightmapTextureMatrix", Type.F32MAT4X4, StorageType.UNIFORM);
		}

		root.rename("modelViewMatrixInverse", "iris_ModelViewMatInverse");
		root.rename("gl_ModelViewMatrixInverse", "iris_ModelViewMatInverse");
		if (root.identifierIndex.has("iris_ModelViewMatInverse")) {
			addIfNotExists(root, t, tree, "iris_ModelViewMatInverse", Type.F32MAT4X4, StorageType.UNIFORM);
		}

		root.rename("projectionMatrixInverse", "iris_ProjMatInverse");
		root.rename("gl_ProjectionMatrixInverse", "iris_ProjMatInverse");
		if (root.identifierIndex.has("iris_ProjMatInverse")) {
			addIfNotExists(root, t, tree, "iris_ProjMatInverse", Type.F32MAT4X4, StorageType.UNIFORM);
		}

		root.rename("normalMatrix", "iris_NormalMat");
		root.rename("gl_NormalMatrix", "iris_NormalMat");
		if (root.identifierIndex.has("iris_NormalMat")) {
			addIfNotExists(root, t, tree, "iris_NormalMat", Type.F32MAT3X3, StorageType.UNIFORM);
		}

		root.replaceReferenceExpressions(t, "chunkOffset", "vec3(0.0)");
		root.replaceReferenceExpressions(t, "textureMatrix", "mat4(1.0)");

		CommonTransformer.upgradeStorageQualifiers(t, tree, root, parameters);

		if (isVertex) {
			removeTopLevelDeclaration(root, "vaPosition", Type.F32VEC3);
			removeTopLevelDeclaration(root, "vaColor", Type.F32VEC4);
			removeTopLevelDeclaration(root, "vaNormal", Type.F32VEC3);
			removeTopLevelDeclaration(root, "vaUV0", Type.F32VEC2);
			removeTopLevelDeclaration(root, "vaUV1", Type.I32VEC2);
			removeTopLevelDeclaration(root, "vaUV2", Type.I32VEC2);

			root.replaceReferenceExpressions(t, "vaPosition", "iris_vtPos");
			root.replaceReferenceExpressions(t, "vaColor", "iris_vtColor");
			root.replaceReferenceExpressions(t, "vaNormal", "iris_vtNormal");
			root.replaceReferenceExpressions(t, "vaUV0", "iris_vtUV0");
			root.replaceReferenceExpressions(t, "vaUV1", "ivec2(0, 10)");
			root.replaceReferenceExpressions(t, "vaUV2", "iris_vtUV2");

			root.rename("gl_MultiTexCoord2", "gl_MultiTexCoord1");
			root.replaceReferenceExpressions(t, "gl_MultiTexCoord0", "vec4(iris_vtUV0, 0.0, 1.0)");
			root.replaceReferenceExpressions(t, "gl_MultiTexCoord1", "vec4(vec2(iris_vtUV2), 0.0, 1.0)");
			CommonTransformer.patchMultiTexCoord3(t, tree, root, parameters);
			CommonTransformer.replaceGlMultiTexCoordBounded(t, root, 4, 7);

			root.replaceReferenceExpressions(t, "gl_Color", "iris_vtColor");
			root.replaceReferenceExpressions(t, "gl_Normal", "iris_vtNormal");
			root.replaceReferenceExpressions(t, "gl_Vertex", "vec4(iris_vtPos, 1.0)");

			replaceVertexCustomAttributes(t, tree, root, parameters);
			injectVertexDecodeAndFtransform(t, tree, root);
		}

		root.replaceReferenceExpressions(t, "gl_ModelViewProjectionMatrix", "(gl_ProjectionMatrix * gl_ModelViewMatrix)");
		root.replaceReferenceExpressions(t, "modelViewMatrix", "iris_transforms.ModelViewMat");
		root.replaceReferenceExpressions(t, "gl_ModelViewMatrix", "iris_transforms.ModelViewMat");
		CommonTransformer.injectForwardZProjection(t, tree);
		root.replaceReferenceExpressions(t, "projectionMatrix", "iris_undoRevZ(iris_ProjMat)");
		root.replaceReferenceExpressions(t, "gl_ProjectionMatrix", "iris_undoRevZ(iris_ProjMat)");
	}
}
