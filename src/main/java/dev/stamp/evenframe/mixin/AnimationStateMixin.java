package dev.stamp.evenframe.mixin;

import dev.stamp.evenframe.RedrawTracker;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The dirty flag is only cleared by tick(). Sodium Extra turns animations off by not calling it,
 * which leaves every animated sprite dirty and redrawn on all mip levels, every tick.
 */
@Mixin(SpriteContents.AnimationState.class)
abstract class AnimationStateMixin implements RedrawTracker {
	@Unique
	private boolean evenframe$drawnSinceTick;

	@Override
	public void evenframe$markDrawn() {
		evenframe$drawnSinceTick = true;
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void evenframe$onTick(CallbackInfo ci) {
		evenframe$drawnSinceTick = false;
	}

	@Inject(method = "needsToDraw", at = @At("HEAD"), cancellable = true)
	private void evenframe$skipUnchanged(CallbackInfoReturnable<Boolean> cir) {
		if (evenframe$drawnSinceTick) {
			cir.setReturnValue(false);
		}
	}
}
