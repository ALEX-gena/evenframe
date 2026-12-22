package dev.stamp.evenframe.mixin;

import java.util.List;

import dev.stamp.evenframe.RedrawTracker;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
abstract class TextureAtlasMixin {
	@Shadow
	private List<SpriteContents.AnimationState> animatedTexturesStates;

	// Not in drawToAtlas: that runs once per mip level and needsToDraw is asked again for each.
	@Inject(method = "uploadAnimationFrames", at = @At("RETURN"))
	private void evenframe$markDrawn(CallbackInfo ci) {
		for (SpriteContents.AnimationState state : animatedTexturesStates) {
			((RedrawTracker) state).evenframe$markDrawn();
		}
	}
}
