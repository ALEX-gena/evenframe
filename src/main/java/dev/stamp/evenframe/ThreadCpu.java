package dev.stamp.evenframe;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** CPU time per thread name, read from /proc so GC and JIT threads are included. Empty outside Linux. */
final class ThreadCpu {
	// USER_HZ, fixed at 100 for user space on x86 and arm.
	private static final double TICKS_PER_SECOND = 100;

	static Map<String, Long> sample() {
		Map<String, Long> ticks = new HashMap<>();
		try (DirectoryStream<Path> tasks = Files.newDirectoryStream(Path.of("/proc/self/task"))) {
			for (Path task : tasks) {
				try {
					add(ticks, Files.readString(task.resolve("stat")));
				} catch (IOException ignored) {
					// thread ended while we were reading
				}
			}
		} catch (IOException e) {
			return Map.of();
		}
		return ticks;
	}

	static void add(Map<String, Long> ticks, String stat) {
		// The name is in parentheses and may itself contain spaces and parentheses.
		int close = stat.lastIndexOf(')');
		String name = stat.substring(stat.indexOf('(') + 1, close).replaceAll("[-#\\s]*\\d+$", "");
		String[] fields = stat.substring(close + 2).split(" ");
		ticks.merge(name, Long.parseLong(fields[11]) + Long.parseLong(fields[12]), Long::sum);
	}

	/** Busiest thread groups between two samples, in percent of one core. */
	static String diff(Map<String, Long> before, Map<String, Long> after, double seconds) {
		return after.entrySet().stream()
				.map(e -> Map.entry(e.getKey(), (e.getValue() - before.getOrDefault(e.getKey(), 0L)) / TICKS_PER_SECOND / seconds * 100))
				.filter(e -> e.getValue() >= 0.5)
				.sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
				.limit(10)
				.map(e -> String.format(Locale.ROOT, "%s %.0f%%", e.getKey(), e.getValue()))
				.collect(Collectors.joining(", "));
	}
}
