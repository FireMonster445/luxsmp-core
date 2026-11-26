package com.luxsmp.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProductionMathTest {
	private static final long MINUTE = 60_000L;
	private static final long HOUR = 60 * MINUTE;

	@Test
	void creditsOnlyElapsedTime() {
		assertEquals(HOUR, ProductionMath.creditedMillis(2 * HOUR, HOUR, 12 * HOUR));
		assertEquals(0L, ProductionMath.creditedMillis(HOUR, HOUR, 12 * HOUR));
	}

	@Test
	void capsOfflineProduction() {
		assertEquals(6 * HOUR, ProductionMath.creditedMillis(100 * HOUR, 0L + 1L, 6 * HOUR));
		assertEquals(0L, ProductionMath.creditedMillis(HOUR, HOUR + 5L, 6 * HOUR));
	}

	@Test
	void producesWholeItems() {
		assertEquals(5, ProductionMath.itemsProduced(10.0, MINUTE / 2));
		assertEquals(0, ProductionMath.itemsProduced(1.0, 1000L));
		assertEquals(0, ProductionMath.itemsProduced(0.0, MINUTE));
		assertEquals(48, ProductionMath.itemsProduced(48.0, MINUTE));
		assertEquals(720, ProductionMath.itemsProduced(12.0, HOUR));
	}

	@Test
	void advancingTimestampPreservesFractions() {
		long start = 1_000_000L;
		long now = start + HOUR;
		// 1 item per minute: one item consumes exactly one minute.
		assertEquals(start + MINUTE, ProductionMath.advanceTimestamp(start, 1.0, 1, now));
		// Two items per minute: each item consumes half a minute.
		assertEquals(start + MINUTE / 2, ProductionMath.advanceTimestamp(start, 2.0, 1, now));
		// 100 items per minute: twelve items consume 7.2 seconds.
		assertEquals(start + 7_200L, ProductionMath.advanceTimestamp(start, 100.0, 12, now));
		// Never advances past now.
		assertEquals(now, ProductionMath.advanceTimestamp(start, 100.0, 10_000, now));
	}

	@Test
	void advanceWithZeroItemsDoesNothing() {
		assertEquals(500L, ProductionMath.advanceTimestamp(500L, 10.0, 0, 10_000L));
		assertTrue(ProductionMath.millisForItems(10.0, 1) > 0L);
	}
}
