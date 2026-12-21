package dev.stamp.evenframe.mixin;

import dev.stamp.evenframe.EvenFrame;
import dev.stamp.evenframe.FrameRecorder.Phase;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@Shadow
	@Final
	public GameRenderer gameRenderer;

	@Inject(method = "runTick", at = @At("HEAD"))
	private void evenframe$beginFrame(CallbackInfo ci) {
		EvenFrame.beginFrame();
	}

	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;runAllTasks()V", shift = At.Shift.AFTER))
	private void evenframe$afterPackets(CallbackInfo ci) {
		EvenFrame.mark(Phase.PACKETS);
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void evenframe$tick(CallbackInfo ci) {
		EvenFrame.markTicked();
	}

	@Inject(method = "tick", at = {
			@At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V"),
			@At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tick(Ljava/util/function/BooleanSupplier;)V"),
			@At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;animateTick(III)V"),
			@At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;tick()V")
	})
	private void evenframe$beforeTickPart(CallbackInfo ci) {
		EvenFrame.mark(Phase.TICK);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V", shift = At.Shift.AFTER))
	private void evenframe$afterEntities(CallbackInfo ci) {
		EvenFrame.mark(Phase.ENTITIES);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tick(Ljava/util/function/BooleanSupplier;)V", shift = At.Shift.AFTER))
	private void evenframe$afterLevel(CallbackInfo ci) {
		EvenFrame.mark(Phase.LEVEL);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;animateTick(III)V", shift = At.Shift.AFTER))
	private void evenframe$afterAmbient(CallbackInfo ci) {
		EvenFrame.mark(Phase.AMBIENT);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/ParticleEngine;tick()V", shift = At.Shift.AFTER))
	private void evenframe$afterParticles(CallbackInfo ci) {
		EvenFrame.mark(Phase.PARTICLES);
	}

	@Inject(method = "renderFrame", at = @At("HEAD"))
	private void evenframe$beforeRenderFrame(CallbackInfo ci) {
		EvenFrame.mark(Phase.TICK);
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
	private void evenframe$beforeRender(CallbackInfo ci) {
		EvenFrame.mark(Phase.HUD_EXTRACT);
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/GpuSurface;present()V"))
	private void evenframe$beforePresent(CallbackInfo ci) {
		EvenFrame.mark(Phase.HUD_RENDER);
	}

	@Inject(method = "renderFrame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;endFrame()V"))
	private void evenframe$afterPresent(CallbackInfo ci) {
		EvenFrame.mark(Phase.PRESENT);
		EvenFrame.limit(gameRenderer.gameRenderState().framerateLimit);
	}
}
