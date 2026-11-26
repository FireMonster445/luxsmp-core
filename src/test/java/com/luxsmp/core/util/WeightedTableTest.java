package com.luxsmp.core.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeightedTableTest {
	record Entry(String name, int weight) {
	}

	@Test
	void ignoresNonPositiveWeights() {
		WeightedTable<Entry> table = WeightedTable.of(
				List.of(new Entry("a", 0), new Entry("b", 5), new Entry("c", -2)), Entry::weight);
		assertEquals(5, table.totalWeight());
		assertEquals(List.of(new Entry("b", 5)), table.entries());
	}

	@Test
	void emptyTableReturnsNull() {
		WeightedTable<Entry> table = WeightedTable.of(List.of(new Entry("a", 0)), Entry::weight);
		assertTrue(table.isEmpty());
		assertNull(table.pick(new Random(1)));
	}

	@Test
	void distributionMatchesWeights() {
		WeightedTable<Entry> table = WeightedTable.of(
				List.of(new Entry("common", 70), new Entry("rare", 25), new Entry("legendary", 5)), Entry::weight);
		Random random = new Random(42);
		int[] counts = new int[3];
		int rolls = 200_000;
		for (int i = 0; i < rolls; i++) {
			Entry picked = table.pick(random);
			for (int index = 0; index < table.entries().size(); index++) {
				if (table.entries().get(index).equals(picked)) {
					counts[index]++;
				}
			}
		}
		assertTrue(counts[0] / (double) rolls > 0.68 && counts[0] / (double) rolls < 0.72);
		assertTrue(counts[1] / (double) rolls > 0.23 && counts[1] / (double) rolls < 0.27);
		assertTrue(counts[2] / (double) rolls > 0.04 && counts[2] / (double) rolls < 0.06);
	}

	@Test
	void chancesSumToOne() {
		WeightedTable<Entry> table = WeightedTable.of(
				List.of(new Entry("a", 3), new Entry("b", 7)), Entry::weight);
		double total = 0.0;
		for (int i = 0; i < table.entries().size(); i++) {
			total += table.chanceOfIndex(i);
		}
		assertEquals(1.0, total, 1.0e-9);
		assertEquals(0.7, table.chanceOf(new Entry("b", 7)), 1.0e-9);
	}
}
