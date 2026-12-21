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

	@Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;tick()V", shift = At.Shift.AFTER))
	private void evenframe$afterTextures(CallbackInfo ci) {
		EvenFrame.mark(Phase.TEXTURES);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;tick()V"))
	private void evenframe$beforeGui(CallbackInfo ci) {
		EvenFrame.mark(Phase.TICK_START);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;tick()V", shift = At.Shift.AFTER))
	private void evenframe$afterGui(CallbackInfo ci) {
		EvenFrame.mark(Phase.GUI);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V"))
	private void evenframe$beforeEntities(CallbackInfo ci) {
		EvenFrame.mark(Phase.INPUT);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tickEntities()V", shift = At.Shift.AFTER))
	private void evenframe$afterEntities(CallbackInfo ci) {
		EvenFrame.mark(Phase.ENTITIES);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/MusicManager;tick()V"))
	private void evenframe$beforeSound(CallbackInfo ci) {
		EvenFrame.mark(Phase.BLOCK_ENTITIES);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;tick(Ljava/util/function/BooleanSupplier;)V"))
	private void evenframe$beforeLevel(CallbackInfo ci) {
		EvenFrame.mark(Phase.SOUND);
	}

	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;animateTick(III)V"))
	private void evenframe$beforeAmbient(CallbackInfo ci) {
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
		EvenFrame.mark(Phase.TICK_END);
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
