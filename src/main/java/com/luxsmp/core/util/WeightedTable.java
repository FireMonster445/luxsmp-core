package com.luxsmp.core.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToIntFunction;

/**
 * Immutable weighted random picker. Weights are integers so probabilities are exact
 * and easy to reason about in configuration files.
 */
public final class WeightedTable<T> {
	private final List<T> entries;
	private final int[] cumulative;
	private final int total;

	private WeightedTable(List<T> entries, int[] cumulative, int total) {
		this.entries = entries;
		this.cumulative = cumulative;
		this.total = total;
	}

	public static <T> WeightedTable<T> of(List<T> values, ToIntFunction<T> weight) {
		List<T> kept = new ArrayList<>();
		List<Integer> cumulative = new ArrayList<>();
		int running = 0;
		for (T value : values) {
			int w = weight.applyAsInt(value);
			if (w <= 0) {
				continue;
			}
			running += w;
			kept.add(value);
			cumulative.add(running);
		}
		int[] offsets = new int[cumulative.size()];
		for (int i = 0; i < offsets.length; i++) {
			offsets[i] = cumulative.get(i);
		}
		return new WeightedTable<>(List.copyOf(kept), offsets, running);
	}

	public boolean isEmpty() {
		return this.entries.isEmpty() || this.total <= 0;
	}

	public int totalWeight() {
		return this.total;
	}

	public List<T> entries() {
		return this.entries;
	}

	/** Returns null when the table has no positive weights. */
	public T pick(Random random) {
		if (isEmpty()) {
			return null;
		}
		int roll = random.nextInt(this.total);
		for (int i = 0; i < this.cumulative.length; i++) {
			if (roll < this.cumulative[i]) {
				return this.entries.get(i);
			}
		}
		return this.entries.getLast();
	}

	public double chanceOf(T value) {
		int index = this.entries.indexOf(value);
		if (index < 0) {
			return 0.0;
		}
		int previous = index == 0 ? 0 : this.cumulative[index - 1];
		return (this.cumulative[index] - previous) / (double) this.total;
	}

	public double chanceOfIndex(int index) {
		if (index < 0 || index >= this.cumulative.length) {
			return 0.0;
		}
		int previous = index == 0 ? 0 : this.cumulative[index - 1];
		return (this.cumulative[index] - previous) / (double) this.total;
	}
}
