package com.luxsmp.core.economy;

import java.util.UUID;

/**
 * The only way LuxSMP touches money. Implementations must be safe to call from the
 * server thread only.
 */
public interface EconomyBridge {
	boolean available();

	long balance(UUID playerId);

	/**
	 * Removes money. Returns true when the withdrawal succeeded. A false result must
	 * never be treated as success.
	 */
	boolean withdraw(UUID playerId, long amount, String reason);

	/** Adds money (refund or reward). */
	boolean deposit(UUID playerId, long amount, String reason);

	String format(long amount);
}
