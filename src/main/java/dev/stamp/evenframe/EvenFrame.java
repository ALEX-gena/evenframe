package dev.stamp.evenframe;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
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
	private static final Logger LOGGER = LoggerFactory.getLogger("evenframe");
	// Vanilla treats this value and up as unlimited.
	private static final int VANILLA_UNLIMITED = 260;
	// Lets the chat screen close before recording starts.
	private static final long START_DELAY_NS = 2_000_000_000L;

	// Alternating short runs, so slow drift in temperature or scene hits both caps alike.
	private static final int COMPARE_ROUNDS = 3;
	private static final int COMPARE_SECONDS = 20;
	private static final long COMPARE_SETTLE_NS = 5_000_000_000L;

	private static final int DEFAULT_CAP = 300;

	private static int cap = DEFAULT_CAP;
	private static FrameRecorder recorder;
	private static final Queue<Integer> compareCaps = new ArrayDeque<>();
	private static boolean comparing;
	private static int capBeforeCompare;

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
				.then(literal("cap")
						.then(argument("fps", IntegerArgumentType.integer(0, 1000))
								.executes(c -> setCap(IntegerArgumentType.getInteger(c, "fps")))))));
	}

	private static int startBench(int seconds) {
		stopCompare();
		recorder = new FrameRecorder(System.nanoTime() + START_DELAY_NS, seconds);
		say("recording " + seconds + " s, starts in 2 s");
		return 1;
	}

	private static int startCompare(int a, int b) {
		stopCompare();
		capBeforeCompare = cap;
		comparing = true;
		for (int i = 0; i < COMPARE_ROUNDS; i++) {
			compareCaps.add(a);
			compareCaps.add(b);
		}
		say("comparing cap " + a + " and " + b + ", takes 150 s, stay in place");
		nextCompareRun();
		return 1;
	}

	private static void nextCompareRun() {
		Integer next = compareCaps.poll();
		if (next == null) {
			stopCompare();
			say("comparison done, cap is back to " + cap);
			return;
		}
		cap = next;
		recorder = new FrameRecorder(System.nanoTime() + COMPARE_SETTLE_NS, COMPARE_SECONDS);
	}

	private static void stopCompare() {
		if (comparing) {
			comparing = false;
			compareCaps.clear();
			recorder = null;
			cap = capBeforeCompare;
		}
	}

	private static int setCap(int fps) {
		stopCompare();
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
			stopCompare();
		} else if (!recorder.beginFrame(System.nanoTime())) {
			FrameRecorder done = recorder;
			recorder = null;
			report(done);
			if (comparing) {
				nextCompareRun();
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
		say(String.format(Locale.ROOT, "cap %d: %.0f fps, 1%% low %.0f, 0.1%% low %.0f, on time for %d %.1f%%, worst %.1f ms",
				cap, s.avgFps(), s.low1Fps(), s.low01Fps(), target, s.onTimePercent(), s.maxMs()));
		if (done.isFull()) {
			say("buffer full, stopped early");
		}
		if (!comparing) {
			say("plain frame ms: " + phases(done.phaseAverages(false)));
			say("tick frame ms: " + phases(done.phaseAverages(true)));
			say("threads: " + done.threads());
		}

		String header = String.format(Locale.ROOT, "%dx%d vsync=%s vanillaLimit=%d cap=%d renderDistance=%d entities=%d",
				mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.enableVsync().get(), vanillaLimit, cap,
				mc.options.renderDistance().get(), mc.level.getEntityCount());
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
