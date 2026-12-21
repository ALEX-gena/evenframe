package dev.stamp.evenframe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ThreadCpuTest {
	private static final String STAT = "12 (%s) S 1 1 1 0 -1 4194560 10 0 0 0 %d %d 0 0 20 0 60 0 100 0 0";

	@Test
	void groupsNumberedThreadsAndHandlesOddNames() {
		Map<String, Long> t = new HashMap<>();
		ThreadCpu.add(t, STAT.formatted("ZWorker#0", 10, 5));
		ThreadCpu.add(t, STAT.formatted("ZWorker#1", 20, 5));
		ThreadCpu.add(t, STAT.formatted("a) b (c", 1, 2));
		assertEquals(Map.of("ZWorker", 40L, "a) b (c", 3L), t);
	}

	@Test
	void reportsPercentOfOneCore() {
		assertEquals("Render 90%, GC 25%", ThreadCpu.diff(Map.of("Render", 100L),
				Map.of("Render", 1000L, "GC", 250L, "idle", 1L), 10));
	}
}
