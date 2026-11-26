package com.luxsmp.core.util;

/** Pure helpers for time based machine production. Kept free of Minecraft types for testing. */
public final class ProductionMath {
	private ProductionMath() {
	}

	/** Elapsed time credited to a machine, capped so offline production cannot run away. */
	public static long creditedMillis(long nowMillis, long lastProducedMillis, long maxOfflineMillis) {
		if (lastProducedMillis <= 0L || lastProducedMillis > nowMillis) {
			return 0L;
		}
		long elapsed = nowMillis - lastProducedMillis;
		if (maxOfflineMillis > 0L && elapsed > maxOfflineMillis) {
			return maxOfflineMillis;
		}
		return elapsed;
	}

	/** Whole items produced for an elapsed window. Fractional progress is preserved by the caller. */
	public static int itemsProduced(double ratePerMinute, long elapsedMillis) {
		if (ratePerMinute <= 0.0 || elapsedMillis <= 0L) {
			return 0;
		}
		double exact = ratePerMinute * (elapsedMillis / 60_000.0);
		return (int) Math.floor(exact);
	}

	/** Milliseconds of production time consumed by a whole number of items. */
	public static long millisForItems(double ratePerMinute, int items) {
		if (ratePerMinute <= 0.0 || items <= 0) {
			return 0L;
		}
		return Math.round(items * 60_000.0 / ratePerMinute);
	}

	/** Advance the production timestamp by exactly the time that was converted into items. */
	public static long advanceTimestamp(long lastProducedMillis, double ratePerMinute, int items, long nowMillis) {
		long consumed = millisForItems(ratePerMinute, items);
		long next = lastProducedMillis + consumed;
		if (next > nowMillis) {
			next = nowMillis;
		}
		return next;
	}
}
