package dev.stamp.evenframe;

import java.util.ArrayList;
import java.util.List;

/** One run of an unattended comparison. */
record Step(int cap, boolean culling) {
	/** Repeats the variants, flipping the order each round so a steady drift cancels out. */
	static List<Step> rounds(List<Step> variants, int rounds) {
		List<Step> plan = new ArrayList<>();
		for (int i = 0; i < rounds; i++) {
			plan.addAll(i % 2 == 0 ? variants : variants.reversed());
		}
		return plan;
	}
}
