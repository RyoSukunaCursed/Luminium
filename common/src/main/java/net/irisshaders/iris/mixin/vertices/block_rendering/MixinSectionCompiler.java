package net.irisshaders.iris.mixin.vertices.block_rendering;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.BufferBuilder;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import net.irisshaders.iris.vertices.BlockSensitiveBufferBuilder;
import net.irisshaders.iris.vertices.ExtendedDataHelper;
import net.irisshaders.iris.vertices.SectionCompilerBlockContext;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.client.model.data.ModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Feeds block & fluid IDs (mc_Entity), light emission, and local section coordinates
 * into vanilla's {@link BufferBuilder} during chunk section compilation so terrain,
 * water, leaves, and grass render with full shaderpack material support without Sodium.
 */
@Mixin(SectionCompiler.class)
public class MixinSectionCompiler {
	@Inject(method = "compile", at = @At("HEAD"))
	private void iris$resetStartedLayers(CallbackInfoReturnable<SectionCompiler.Results> cir) {
		SectionCompilerBlockContext ctx = SectionCompilerBlockContext.THREAD_LOCAL.get();
		ctx.reset();
		ctx.blockStateIds = WorldRenderingSettings.INSTANCE.getBlockStateIds();
	}

	@Inject(method = "compile", at = @At("RETURN"))
	private void iris$clearStartedLayers(CallbackInfoReturnable<SectionCompiler.Results> cir) {
		SectionCompilerBlockContext.THREAD_LOCAL.get().reset();
	}

	@WrapOperation(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/FluidRenderer;tesselate(Lnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/client/renderer/block/FluidRenderer$Output;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"
		)
	)
	private void iris$wrapFluidTesselate(
		FluidRenderer instance,
		BlockAndTintGetter region,
		BlockPos pos,
		FluidRenderer.Output output,
		BlockState blockState,
		FluidState fluidState,
		Operation<Void> original
	) {
		SectionCompilerBlockContext ctx = SectionCompilerBlockContext.THREAD_LOCAL.get();
		Object2IntMap<BlockState> blockStateIds = ctx.blockStateIds;
		if (blockStateIds == null) {
			original.call(instance, region, pos, output, blockState, fluidState);
			return;
		}

		BlockState fluidBlockState = fluidState.createLegacyBlock();
		int blockId = blockStateIds.getOrDefault(fluidBlockState, -1);
		byte lightEmission = (byte) fluidBlockState.getLightEmission();
		int localX = SectionPos.sectionRelative(pos.getX());
		int localY = SectionPos.sectionRelative(pos.getY());
		int localZ = SectionPos.sectionRelative(pos.getZ());

		ctx.active = true;
		ctx.blockId = blockId;
		ctx.renderType = (byte) ExtendedDataHelper.FLUID_RENDER_TYPE;
		ctx.lightEmission = lightEmission;
		ctx.localX = localX;
		ctx.localY = localY;
		ctx.localZ = localZ;

		BufferBuilder[] builders = ctx.activeBuilders;
		int count = ctx.activeBuilderCount;
		for (int i = 0; i < count; i++) {
			((BlockSensitiveBufferBuilder) builders[i]).beginBlock(blockId, ctx.renderType, lightEmission, localX, localY, localZ);
		}
		try {
			original.call(instance, region, pos, output, blockState, fluidState);
		} finally {
			ctx.active = false;
			int endCount = ctx.activeBuilderCount;
			for (int i = 0; i < endCount; i++) {
				((BlockSensitiveBufferBuilder) builders[i]).endBlock();
			}
		}
	}

	@WrapOperation(
		method = "compile",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/block/ModelBlockRenderer;tesselateBlock(Lnet/minecraft/client/renderer/block/BlockQuadOutput;FFFLnet/minecraft/client/renderer/block/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/dispatch/BlockStateModel;JLnet/minecraftforge/client/model/data/ModelData;)V"
		)
	)
	private void iris$wrapBlockTesselate(
		ModelBlockRenderer instance,
		BlockQuadOutput output,
		float x,
		float y,
		float z,
		BlockAndTintGetter region,
		BlockPos pos,
		BlockState blockState,
		BlockStateModel model,
		long seed,
		ModelData modelData,
		Operation<Void> original
	) {
		SectionCompilerBlockContext ctx = SectionCompilerBlockContext.THREAD_LOCAL.get();
		Object2IntMap<BlockState> blockStateIds = ctx.blockStateIds;
		if (blockStateIds == null) {
			original.call(instance, output, x, y, z, region, pos, blockState, model, seed, modelData);
			return;
		}

		int blockId = blockStateIds.getOrDefault(blockState, -1);
		byte lightEmission = (byte) blockState.getLightEmission();
		int localX = SectionPos.sectionRelative(pos.getX());
		int localY = SectionPos.sectionRelative(pos.getY());
		int localZ = SectionPos.sectionRelative(pos.getZ());

		ctx.active = true;
		ctx.blockId = blockId;
		ctx.renderType = (byte) ExtendedDataHelper.BLOCK_RENDER_TYPE;
		ctx.lightEmission = lightEmission;
		ctx.localX = localX;
		ctx.localY = localY;
		ctx.localZ = localZ;

		BufferBuilder[] builders = ctx.activeBuilders;
		int count = ctx.activeBuilderCount;
		for (int i = 0; i < count; i++) {
			((BlockSensitiveBufferBuilder) builders[i]).beginBlock(blockId, ctx.renderType, lightEmission, localX, localY, localZ);
		}
		try {
			original.call(instance, output, x, y, z, region, pos, blockState, model, seed, modelData);
		} finally {
			ctx.active = false;
			int endCount = ctx.activeBuilderCount;
			for (int i = 0; i < endCount; i++) {
				((BlockSensitiveBufferBuilder) builders[i]).endBlock();
			}
		}
	}

	@Inject(method = "getOrBeginLayer", at = @At("RETURN"))
	private void iris$applyBlockContextToNewLayer(
		Map<ChunkSectionLayer, BufferBuilder> startedLayers,
		SectionBufferBuilderPack buffers,
		ChunkSectionLayer layer,
		CallbackInfoReturnable<BufferBuilder> cir
	) {
		SectionCompilerBlockContext ctx = SectionCompilerBlockContext.THREAD_LOCAL.get();
		BufferBuilder builder = cir.getReturnValue();
		ctx.registerBuilder(builder);
		if (ctx.active) {
			((BlockSensitiveBufferBuilder) builder).beginBlock(
				ctx.blockId, ctx.renderType, ctx.lightEmission, ctx.localX, ctx.localY, ctx.localZ
			);
		}
	}
}
