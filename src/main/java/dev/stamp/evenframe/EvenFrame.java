package dev.stamp.evenframe;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Queue;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.FramerateLimiter;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EvenFrame implements ClientModInitializer {
	static final Logger LOGGER = LoggerFactory.getLogger("evenframe");
	// Vanilla treats this value and up as unlimited.
	private static final int VANILLA_UNLIMITED = 260;
	private static final int DEFAULT_CAP = 120;
	// Lets the chat screen close before recording starts.
	private static final long START_DELAY_NS = 2_000_000_000L;

	private static final int COMPARE_ROUNDS = 3;
	private static final int COMPARE_SECONDS = 20;
	private static final int AUTO_SECONDS = 30;
	private static final int AUTO_WARMUP_SECONDS = 300;
	private static final int SETTLE_SECONDS = 5;

	private static int cap = DEFAULT_CAP;
	private static FrameRecorder recorder;
	private static final Queue<Step> plan = new ArrayDeque<>();
	private static int planSeconds;
	private static boolean quitAfterPlan;
	// What to go back to after a plan, null when none is running.
	private static Step before;

	@Override
	public void onInitializeClient() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("evenframe")
				.then(literal("bench")
						.executes(c -> startBench(60))
						.then(argument("seconds", IntegerArgumentType.integer(5, 300))
								.executes(c -> startBench(IntegerArgumentType.getInteger(c, "seconds")))))
				.then(literal("compare")
						.then(argument("a", IntegerArgumentType.integer(0, 1000))
								.then(argument("b", IntegerArgumentType.integer(0, 1000))
										.executes(c -> startCompare(IntegerArgumentType.getInteger(c, "a"),
												IntegerArgumentType.getInteger(c, "b"))))))
				.then(literal("auto").executes(c -> startAuto()))
				.then(literal("cap")
						.then(argument("fps", IntegerArgumentType.integer(0, 1000))
								.executes(c -> setCap(IntegerArgumentType.getInteger(c, "fps")))))));
	}

	private static int startBench(int seconds) {
		stopPlan();
		recorder = new FrameRecorder(System.nanoTime() + START_DELAY_NS, seconds);
		say("recording " + seconds + " s, starts in 2 s");
		return 1;
	}

	private static int startCompare(int a, int b) {
		boolean culling = Culling.isEnabled();
		startPlan(List.of(new Step(a, culling), new Step(b, culling)), COMPARE_SECONDS, SETTLE_SECONDS);
		say("comparing cap " + a + " and " + b + ", takes 150 s, stay in place");
		return 1;
	}

	private static int startAuto() {
		List<Step> variants = new ArrayList<>();
		for (int variantCap : new int[] {0, DEFAULT_CAP}) {
			variants.add(new Step(variantCap, true));
			if (Culling.isAvailable()) {
				variants.add(new Step(variantCap, false));
			}
		}
		startPlan(variants, AUTO_SECONDS, AUTO_WARMUP_SECONDS);
		quitAfterPlan = true;
		int minutes = (AUTO_WARMUP_SECONDS + plan.size() * (AUTO_SECONDS + SETTLE_SECONDS)) / 60 + 1;
		say("auto started, the game closes in about " + minutes + " min. /evenframe cap " + before.cap() + " cancels");
		return 1;
	}

	private static void startPlan(List<Step> variants, int seconds, int delaySeconds) {
		stopPlan();
		before = new Step(cap, Culling.isEnabled());
		planSeconds = seconds;
		plan.addAll(Step.rounds(variants, COMPARE_ROUNDS));
		nextStep(delaySeconds);
	}

	private static void nextStep(int delaySeconds) {
		Step next = plan.poll();
		if (next == null) {
			boolean quit = quitAfterPlan;
			stopPlan();
			say("plan done, cap is back to " + cap);
			if (quit) {
				Minecraft.getInstance().stop();
			}
			return;
		}
		cap = next.cap();
		Culling.setEnabled(next.culling());
		recorder = new FrameRecorder(System.nanoTime() + delaySeconds * 1_000_000_000L, planSeconds);
	}

	private static void stopPlan() {
		if (before != null) {
			cap = before.cap();
			Culling.setEnabled(before.culling());
			before = null;
			plan.clear();
			recorder = null;
			quitAfterPlan = false;
		}
	}

	private static int setCap(int fps) {
		stopPlan();
		cap = fps;
		say(fps == 0 ? "cap off" : "cap " + fps + " fps (needs Max Framerate: Unlimited)");
		return 1;
	}

	public static void beginFrame() {
		if (recorder == null) {
			return;
		}
		if (Minecraft.getInstance().level == null) {
			LOGGER.warn("Left the world, benchmark cancelled");
			recorder = null;
			stopPlan();
		} else if (!recorder.beginFrame(System.nanoTime())) {
			FrameRecorder done = recorder;
			recorder = null;
			report(done);
			if (before != null) {
				nextStep(SETTLE_SECONDS);
			}
		} else {
			// Standing still for a minute would trip the vanilla AFK limit and ruin the numbers.
			Minecraft.getInstance().getFramerateLimitTracker().onInputReceived();
		}
	}

	public static void mark(FrameRecorder.Phase phase) {
		if (recorder != null) {
			recorder.mark(phase, System.nanoTime());
		}
	}

	public static void markTicked() {
		if (recorder != null) {
			recorder.markTicked();
		}
	}

	public static void limit(int vanillaLimit) {
		if (cap > 0 && vanillaLimit >= VANILLA_UNLIMITED) {
			FramerateLimiter.limitDisplayFPS(cap);
			mark(FrameRecorder.Phase.LIMIT);
		}
	}

	private static void report(FrameRecorder done) {
		Minecraft mc = Minecraft.getInstance();
		int vanillaLimit = mc.options.framerateLimit().get();
		int target = vanillaLimit < VANILLA_UNLIMITED ? vanillaLimit : cap > 0 ? cap : DEFAULT_CAP;
		FrameStats s = done.stats(target);
		say(String.format(Locale.ROOT, "cap %d%s: %.0f fps, 1%% low %.0f, 0.1%% low %.0f, on time for %d %.1f%%, worst %.1f ms",
				cap, Culling.isAvailable() && !Culling.isEnabled() ? " culling off" : "",
				s.avgFps(), s.low1Fps(), s.low01Fps(), target, s.onTimePercent(), s.maxMs()));
		if (done.isFull()) {
			say("buffer full, stopped early");
		}
		if (before == null) {
			say("plain frame ms: " + phases(done.phaseAverages(false)));
			say("tick frame ms: " + phases(done.phaseAverages(true)));
			say("threads: " + done.threads());
		}

		String header = String.format(Locale.ROOT, "%dx%d vsync=%s vanillaLimit=%d cap=%d renderDistance=%d entities=%d culling=%s",
				mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.enableVsync().get(), vanillaLimit, cap,
				mc.options.renderDistance().get(), mc.level.getEntityCount(), Culling.isEnabled());
		String name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".csv";
		Path file = FabricLoader.getInstance().getGameDir().resolve("evenframe").resolve(name);
		try {
			done.writeCsv(file, header);
			LOGGER.info("Wrote {}", file);
		} catch (IOException e) {
			LOGGER.error("Could not write {}", file, e);
			say("could not write the CSV, see the log");
		}
	}

	private static String phases(double[] ms) {
		StringBuilder sb = new StringBuilder();
		for (FrameRecorder.Phase p : FrameRecorder.Phase.values()) {
			if (ms[p.ordinal()] >= 0.05) {
				sb.append(String.format(Locale.ROOT, "%s %.2f  ", p.name().toLowerCase(Locale.ROOT), ms[p.ordinal()]));
			}
		}
		return sb.toString().trim();
	}

	private static void say(String text) {
		LOGGER.info(text);
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.sendSystemMessage(Component.literal("[evenframe] " + text));
		}
	}
}
