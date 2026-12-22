package dev.stamp.evenframe.mixin;

import dev.stamp.evenframe.EvenFrame;
import dev.stamp.evenframe.FrameRecorder.Phase;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Other renderers patch this method heavily. A mark that can't be placed only merges two phases, so none are required.
@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	private static final String SUBMIT = "Lnet/minecraft/client/renderer/LevelRenderer;submitFeatures(Lnet/minecraft/client/renderer/state/level/LevelRenderState;Lnet/minecraft/client/renderer/SubmitNodeCollector;Z)V";
	private static final String PREPARE = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;prepareFrame(Lnet/minecraft/client/renderer/SubmitNodeStorage;)Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;";
	private static final String EXECUTE = "Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;execute(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder$Inspector;)V";

	@Inject(method = "render", at = @At(value = "INVOKE", target = SUBMIT), require = 0)
	private void evenframe$beforeSubmit(CallbackInfo ci) {
		EvenFrame.mark(Phase.WORLD_SETUP);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = SUBMIT, shift = At.Shift.AFTER), require = 0)
	private void evenframe$afterSubmit(CallbackInfo ci) {
		EvenFrame.mark(Phase.SUBMIT);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = PREPARE, shift = At.Shift.AFTER), require = 0)
	private void evenframe$afterPrepare(CallbackInfo ci) {
		EvenFrame.mark(Phase.PREPARE);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = EXECUTE), require = 0)
	private void evenframe$beforeExecute(CallbackInfo ci) {
		EvenFrame.mark(Phase.WORLD_SETUP);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = EXECUTE, shift = At.Shift.AFTER), require = 0)
	private void evenframe$afterExecute(CallbackInfo ci) {
		EvenFrame.mark(Phase.DRAW);
	}

	@Inject(method = "render", at = @At("RETURN"), require = 0)
	private void evenframe$afterRender(CallbackInfo ci) {
		EvenFrame.mark(Phase.CHUNKS);
	}
}
