package dev.stamp.evenframe.mixin;

import dev.stamp.evenframe.EvenFrame;
import dev.stamp.evenframe.FrameRecorder.Phase;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "extract", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;extractRenderState(Lnet/minecraft/client/DeltaTracker;ZZ)V"))
	private void evenframe$beforeHudExtract(CallbackInfo ci) {
		EvenFrame.mark(Phase.WORLD_EXTRACT);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/render/GuiRenderer;render()V"))
	private void evenframe$beforeHudRender(CallbackInfo ci) {
		EvenFrame.mark(Phase.WORLD_RENDER);
	}
}
