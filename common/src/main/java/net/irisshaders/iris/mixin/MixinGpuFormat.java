package net.irisshaders.iris.mixin;

import com.mojang.renderpearl.api.GpuFormat;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

@Mixin(GpuFormat.class)
public abstract class MixinGpuFormat {
	@Shadow
	@Final
	@Mutable
	private static GpuFormat[] $VALUES;

	@Invoker("<init>")
	private static GpuFormat iris$create(String name, int ordinal, GpuFormat.ComponentType componentType, int componentCount) {
		throw new AssertionError();
	}

	@Inject(method = "<clinit>", at = @At("RETURN"))
	private static void iris$addFormats(CallbackInfo ci) {
		int start = $VALUES.length;
		GpuFormat[] extended = Arrays.copyOf($VALUES, start + 4);
		extended[start] = iris$create("IRIS_RGB565_UNORM", start, GpuFormat.ComponentType.OPAQUE_16, 1);
		extended[start + 1] = iris$create("IRIS_RGB5A1_UNORM", start + 1, GpuFormat.ComponentType.OPAQUE_16, 1);
		extended[start + 2] = iris$create("IRIS_RGBA4_UNORM", start + 2, GpuFormat.ComponentType.OPAQUE_16, 1);
		extended[start + 3] = iris$create("IRIS_RGB9E5_FLOAT", start + 3, GpuFormat.ComponentType.OPAQUE_32, 1);
		$VALUES = extended;
	}
}
