package dev.stamp.evenframe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import dev.stamp.evenframe.FrameRecorder.Phase;
import org.junit.jupiter.api.Test;

class FrameStatsTest {
	@Test
	void slowFramesOnlyMoveTheLows() {
		int[] ns = new int[1000];
		Arrays.fill(ns, 2_000_000);
		Arrays.fill(ns, 0, 10, 10_000_000);
		FrameStats s = FrameStats.of(ns, 1000, 300);
		assertEquals(1000 / 2.08, s.avgFps(), 0.01);
		assertEquals(100, s.low1Fps(), 0.01);
		assertEquals(99, s.onTimePercent(), 0.01);
		assertEquals(10, s.maxMs(), 0.001);
	}

	@Test
	void onTimeFollowsTheTarget() {
		int[] ns = {4_170_000};
		assertEquals(100, FrameStats.of(ns, 1, 240).onTimePercent(), 0.01);
		assertEquals(0, FrameStats.of(ns, 1, 300).onTimePercent(), 0.01);
	}

	@Test
	void ignoresUnusedSlotsAndEmptyRuns() {
		assertEquals(500, FrameStats.of(new int[] {2_000_000, 0, 0}, 1, 300).avgFps(), 0.01);
		assertEquals(0, FrameStats.of(new int[5], 0, 300).frames());
	}

	@Test
	void recorderSplitsFramesIntoPhases() {
		FrameRecorder r = new FrameRecorder(1_000_000, 1);
		assertTrue(r.beginFrame(500_000));
		r.mark(Phase.ENTITIES, 600_000);
		assertTrue(r.beginFrame(1_000_000));
		r.markTicked();
		r.mark(Phase.ENTITIES, 2_000_000);
		r.mark(Phase.WORLD_RENDER, 5_000_000);
		assertTrue(r.beginFrame(6_000_000));
		assertFalse(r.beginFrame(1_001_000_000));
		assertEquals(2, r.stats(300).frames());
		double[] ms = r.phaseAverages(true);
		assertEquals(1, ms[Phase.ENTITIES.ordinal()], 1e-9);
		assertEquals(3, ms[Phase.WORLD_RENDER.ordinal()], 1e-9);
		assertEquals(1, ms[Phase.OTHER.ordinal()], 1e-9);
	}
}
