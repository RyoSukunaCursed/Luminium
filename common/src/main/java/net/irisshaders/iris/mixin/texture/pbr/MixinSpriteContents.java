package net.irisshaders.iris.mixin.texture.pbr;

import net.irisshaders.iris.compat.vividium.VividiumOptionalCompat;
import net.irisshaders.iris.platform.IrisPlatformHelpers;
import net.irisshaders.iris.pbr.texture.PBRSpriteHolder;
import net.irisshaders.iris.pbr.texture.SpriteContentsExtension;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteContents.class)
public class MixinSpriteContents implements SpriteContentsExtension {
	@Unique
	private PBRSpriteHolder pbrHolder;

	@Dynamic("Added by Sodium")
	@SuppressWarnings("target")
	@Inject(method = "sodium$setActive(Z)V", at = @At("TAIL"), remap = false, require = 0)
	private void iris$onTailMarkActive(CallbackInfo ci) {
		PBRSpriteHolder pbrHolder = this.getPBRHolder();
		if (pbrHolder != null) {
			TextureAtlasSprite normalSprite = pbrHolder.getNormalSprite();
			TextureAtlasSprite specularSprite = pbrHolder.getSpecularSprite();
			if (normalSprite != null && IrisPlatformHelpers.getInstance().isModLoaded("vividium")) {
				VividiumOptionalCompat.markSpriteActive(normalSprite);
			}
			if (specularSprite != null && IrisPlatformHelpers.getInstance().isModLoaded("vividium")) {
				VividiumOptionalCompat.markSpriteActive(specularSprite);
			}
		}
	}

	@Override
	public PBRSpriteHolder getPBRHolder() {
		return pbrHolder;
	}

	@Override
	public PBRSpriteHolder getOrCreatePBRHolder() {
		if (pbrHolder == null) {
			pbrHolder = new PBRSpriteHolder();
		}
		return pbrHolder;
	}
}
