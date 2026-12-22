package dev.stamp.evenframe;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public final class FrameRecorder {
	public enum Phase {
		PACKETS, TEXTURES, TICK_START, GUI, INPUT, ENTITIES, BLOCK_ENTITIES, SOUND, LEVEL, AMBIENT, PARTICLES, TICK_END,
		WORLD_EXTRACT, HUD_EXTRACT, WORLD_SETUP, SUBMIT, PREPARE, DRAW, CHUNKS, HAND, HUD_RENDER, PRESENT, LIMIT, OTHER
	}

	private static final Phase[] PHASES = Phase.values();
	private static final int MAX_FPS = 2000;

	private final int[] frameNs;
	private final int[][] phaseNs;
	private final boolean[] ticked;
	private final long startNs;
	private final long endNs;
	private int count;
	private long frameStart;
	private Map<String, Long> threadsBefore;
	private long lastMark;

	FrameRecorder(long startNs, int seconds) {
		int capacity = seconds * MAX_FPS;
		frameNs = new int[capacity];
		phaseNs = new int[PHASES.length][capacity];
		ticked = new boolean[capacity];
		this.startNs = startNs;
		endNs = startNs + seconds * 1_000_000_000L;
	}

	/** Closes the previous frame and opens the next. Returns false once the recording is over. */
	boolean beginFrame(long now) {
		if (now < startNs) {
			return true;
		}
		if (frameStart != 0) {
			mark(Phase.OTHER, now);
			frameNs[count] = (int) Math.min(now - frameStart, Integer.MAX_VALUE);
			count++;
		} else {
			threadsBefore = ThreadCpu.sample();
		}
		frameStart = now;
		lastMark = now;
		return now < endNs && count < frameNs.length;
	}

	/** Charges the time since the previous mark to the given phase. */
	void mark(Phase phase, long now) {
		if (frameStart != 0) {
			phaseNs[phase.ordinal()][count] += (int) Math.min(now - lastMark, Integer.MAX_VALUE - phaseNs[phase.ordinal()][count]);
			lastMark = now;
		}
	}

	void markTicked() {
		if (frameStart != 0) {
			ticked[count] = true;
		}
	}

	boolean isFull() {
		return count == frameNs.length;
	}

	FrameStats stats(int targetFps) {
		return FrameStats.of(frameNs, count, targetFps);
	}

	String threads() {
		return ThreadCpu.diff(threadsBefore, ThreadCpu.sample(), (lastMark - startNs) / 1e9);
	}

	/** Average ms per phase, over frames that ran a client tick or over those that did not. */
	double[] phaseAverages(boolean withTick) {
		double[] avg = new double[PHASES.length];
		int n = 0;
		for (int i = 0; i < count; i++) {
			if (ticked[i] == withTick) {
				n++;
				for (int p = 0; p < avg.length; p++) {
					avg[p] += phaseNs[p][i] / 1e6;
				}
			}
		}
		for (int p = 0; p < avg.length; p++) {
			avg[p] /= Math.max(1, n);
		}
		return avg;
	}

	void writeCsv(Path file, String header) throws IOException {
		Files.createDirectories(file.getParent());
		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
			out.println("# " + header);
			out.print("frame_ns,ticked");
			for (Phase p : PHASES) {
				out.print("," + p.name().toLowerCase() + "_ns");
			}
			out.println();
			for (int i = 0; i < count; i++) {
				out.print(frameNs[i] + "," + (ticked[i] ? 1 : 0));
				for (int[] phase : phaseNs) {
					out.print("," + phase[i]);
				}
				out.println();
			}
			if (out.checkError()) {
				throw new IOException("Could not write " + file);
			}
		}
	}
}
