package dev.stamp.evenframe;

import java.util.Arrays;

public record FrameStats(int frames, double avgFps, double low1Fps, double low01Fps, double onTimePercent, double maxMs) {
	static FrameStats of(int[] frameNs, int count, int targetFps) {
		if (count == 0) {
			return new FrameStats(0, 0, 0, 0, 0, 0);
		}
		int[] sorted = Arrays.copyOf(frameNs, count);
		Arrays.sort(sorted);
		// The limiter itself wobbles a little, so allow 5%.
		double onTimeNs = 1.05e9 / targetFps;
		int onTime = 0;
		for (int ns : sorted) {
			if (ns <= onTimeNs) {
				onTime++;
			}
		}
		return new FrameStats(count, slowestFps(sorted, count), slowestFps(sorted, count / 100),
				slowestFps(sorted, count / 1000), 100.0 * onTime / count, sorted[count - 1] / 1e6);
	}

	// Average fps over the n slowest frames.
	private static double slowestFps(int[] sorted, int n) {
		n = Math.max(1, n);
		long total = 0;
		for (int i = sorted.length - n; i < sorted.length; i++) {
			total += sorted[i];
		}
		return n * 1e9 / Math.max(1, total);
	}
}
