package dev.stamp.evenframe;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class StepTest {
	@Test
	void everyOtherRoundIsReversed() {
		Step a = new Step(0, true);
		Step b = new Step(120, true);
		assertEquals(List.of(a, b, b, a, a, b), Step.rounds(List.of(a, b), 3));
	}
}
