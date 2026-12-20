package net.irisshaders.iris.pipeline.transform.transformer;

import io.github.douira.glsl_transformer.ast.node.TranslationUnit;
import io.github.douira.glsl_transformer.ast.node.type.qualifier.StorageQualifier.StorageType;
import io.github.douira.glsl_transformer.ast.query.Root;
import io.github.douira.glsl_transformer.ast.transform.ASTInjectionPoint;
import io.github.douira.glsl_transformer.ast.transform.ASTParser;
import io.github.douira.glsl_transformer.util.Type;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import net.irisshaders.iris.pipeline.transform.parameter.VanillaParameters;

import static net.irisshaders.iris.pipeline.transform.transformer.CommonTransformer.addIfNotExists;

public class VanillaCoreTransformer {
	public static void transform(
		ASTParser t,
		TranslationUnit tree,
		Root root,
		VanillaParameters parameters) {

		if (parameters.inputs.hasOverlay()) {
			if (!parameters.inputs.isText()) {
				EntityPatcher.patchOverlayColor(t, tree, root, parameters);
			}
			EntityPatcher.patchEntityId(t, tree, root, parameters);
		}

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
			"struct iris_FogParameters {" +
				"vec4 color;" +
				"float density;" +
				"float start;" +
				"float end;" +
				"float scale;" +
				"};",
			"iris_FogParameters irisInt_Fog = iris_FogParameters(iris_fogP.FogColor, 0.0, iris_fogP.FogEnvironmentalStart, iris_fogP.FogEnvironmentalEnd, 1.0 / (iris_fogP.FogEnvironmentalEnd - iris_fogP.FogEnvironmentalStart));");

		if (parameters.usesChunkSection) {
			tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS, """
				layout(std140) uniform iris_ChunkSection {
				    mat4 ModelViewMat;
				    float ChunkVisibility;
				    ivec2 TextureSize;
				    ivec3 ChunkPosition;
				} iris_chunkSection;
				""",
				"""
					layout(std140) uniform iris_Projection {
					    mat4 iris_ProjMat;
					};
					""",
				"""
					layout(std140) uniform iris_Globals {
	    ivec3 CameraBlockPos;
	    vec3 CameraOffset;
	    vec2 ScreenSize;
	    float GlintAlpha;
	    float GameTime;
	    int MenuBlurRadius;
	    int UseRgss;
					} iris_globalInfo;
					""");
		} else {
			tree.parseAndInjectNodes(t, ASTInjectionPoint.BEFORE_DECLARATIONS, """
				layout(std140) uniform iris_DynamicTransforms {
				    mat4 ModelViewMat;
				    vec4 ColorModulator;
				    vec3 ModelOffset;
				    mat4 TextureMat;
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
	    vec3 CameraOffset;
	    vec2 ScreenSize;
	    float GlintAlpha;
	    float GameTime;
	    int MenuBlurRadius;
	    int UseRgss;
					} iris_globalInfo;
					""");
		}

		CommonTransformer.transform(t, tree, root, parameters, true);
		root.rename("alphaTestRef", "iris_currentAlphaTest");
		String modelViewExpr = parameters.usesChunkSection ? "iris_chunkSection.ModelViewMat" : "iris_transforms.ModelViewMat";
		root.replaceReferenceExpressions(t, "modelViewMatrix", modelViewExpr);
		root.replaceReferenceExpressions(t, "gl_ModelViewMatrix", modelViewExpr);
		root.rename("modelViewMatrixInverse", "iris_ModelViewMatInverse");
		root.rename("gl_ModelViewMatrixInverse", "iris_ModelViewMatInverse");
		root.replaceReferenceExpressions(t, "projectionMatrix", "iris_ProjMat");
		root.replaceReferenceExpressions(t, "gl_ProjectionMatrix", "iris_ProjMat");
		root.rename("projectionMatrixInverse", "iris_ProjMatInverse");
		root.rename("gl_ProjectionMatrixInverse", "iris_ProjMatInverse");
		String textureMatExpr = parameters.usesChunkSection ? "mat4(1.0)" : "iris_transforms.TextureMat";
		root.replaceReferenceExpressions(t, "textureMatrix", textureMatExpr);

		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix0, textureMatExpr);
		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix1,
			"mat4(vec4(0.00390625, 0.0, 0.0, 0.0), vec4(0.0, 0.00390625, 0.0, 0.0), vec4(0.0, 0.0, 0.00390625, 0.0), vec4(0.03125, 0.03125, 0.03125, 1.0))");
		root.replaceExpressionMatches(t, CommonTransformer.glTextureMatrix2,
			"mat4(vec4(0.00390625, 0.0, 0.0, 0.0), vec4(0.0, 0.00390625, 0.0, 0.0), vec4(0.0, 0.0, 0.00390625, 0.0), vec4(0.03125, 0.03125, 0.03125, 1.0))");
		root.rename("normalMatrix", "iris_NormalMat");
		root.rename("gl_NormalMatrix", "iris_NormalMat");
		addIfNotExists(root, t, tree, "iris_NormalMat", Type.F32MAT3X3, StorageType.UNIFORM);
		root.replaceReferenceExpressions(t, "chunkOffset",
			parameters.usesChunkSection
				? "(vec3(iris_chunkSection.ChunkPosition - iris_globalInfo.CameraBlockPos) + iris_globalInfo.CameraOffset)"
				: "iris_transforms.ModelOffset");

		CommonTransformer.upgradeStorageQualifiers(t, tree, root, parameters);

		if (parameters.type == PatchShaderType.VERTEX) {
			CommonTransformer.patchIntegerAttribute(t, tree, root, "mc_Entity", "iris_Entity", parameters.inputs.getEntityComponents());
			CommonTransformer.patchIntegerAttribute(t, tree, root, "at_midBlock", "iris_MidBlock", parameters.inputs.getMidBlockComponents());

			root.replaceReferenceExpressions(t, "gl_Vertex", "vec4(iris_Position, 1.0)");
			root.rename("vaPosition", "iris_Position");
			if (parameters.inputs.hasColor()) {
				String colorExpr = parameters.usesChunkSection ? "iris_Color" : "iris_Color * iris_transforms.ColorModulator";
				root.replaceReferenceExpressions(t, "vaColor", colorExpr);
				root.replaceReferenceExpressions(t, "gl_Color", colorExpr);
			} else {
				String colorExpr = parameters.usesChunkSection ? "vec4(1.0)" : "iris_transforms.ColorModulator";
				root.replaceReferenceExpressions(t, "vaColor", colorExpr);
				root.replaceReferenceExpressions(t, "gl_Color", colorExpr);
			}
			root.rename("vaNormal", "iris_Normal");
			root.rename("gl_Normal", "iris_Normal");
			root.rename("vaUV0", "iris_UV0");
			root.replaceReferenceExpressions(t, "gl_MultiTexCoord0", "vec4(iris_UV0, 0.0, 1.0)");
			if (parameters.inputs.hasLight()) {
				root.replaceReferenceExpressions(t, "gl_MultiTexCoord1", "vec4(iris_UV2, 0.0, 1.0)");
				root.replaceReferenceExpressions(t, "gl_MultiTexCoord2", "vec4(iris_UV2, 0.0, 1.0)");
				root.rename("vaUV2", "iris_UV2");
			} else {
				root.replaceReferenceExpressions(t, "gl_MultiTexCoord1", "vec4(240.0, 240.0, 0.0, 1.0)");
				root.replaceReferenceExpressions(t, "gl_MultiTexCoord2", "vec4(240.0, 240.0, 0.0, 1.0)");
				root.rename("vaUV2", "iris_UV2");
			}
			root.rename("vaUV1", "iris_UV1");

			addIfNotExists(root, t, tree, "iris_Color", Type.F32VEC4, StorageType.IN);
			addIfNotExists(root, t, tree, "iris_Position", Type.F32VEC3, StorageType.IN);
			addIfNotExists(root, t, tree, "iris_Normal", Type.F32VEC3, StorageType.IN);
			addIfNotExists(root, t, tree, "iris_UV0", Type.F32VEC2, StorageType.IN);
			addIfNotExists(root, t, tree, "iris_UV1", Type.F32VEC2, StorageType.IN);
			addIfNotExists(root, t, tree, "iris_UV2", Type.F32VEC2, StorageType.IN);
		}
	}
}
