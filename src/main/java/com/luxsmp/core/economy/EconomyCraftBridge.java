package com.luxsmp.core.economy;

import com.reazip.economycraft.api.v1.BalanceMutationResult;
import com.reazip.economycraft.api.v1.EconomyCraftApi;
import com.reazip.economycraft.api.v1.MutationSource;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;

import java.util.UUID;

/**
 * EconomyCraft 1.10.0_26.3 Developer API v1 bridge.
 *
 * <p>All EconomyCraft imports are confined to this class. The API is supplied by the
 * EconomyCraft jar itself (no separate artifact), so this class is only loaded after
 * Fabric reports the {@code economycraft} mod as present.</p>
 */
public final class EconomyCraftBridge implements EconomyBridge {
	private static final String NAMESPACE = "luxsmp";

	private final MinecraftServer server;
	private final Logger logger;

	public EconomyCraftBridge(MinecraftServer server, Logger logger) {
		this.server = server;
		this.logger = logger;
	}

	private EconomyCraftApi api() {
		return EconomyCraftApi.get(this.server);
	}

	@Override
	public boolean available() {
		try {
			this.api().balances();
			return true;
		} catch (IllegalStateException notReady) {
			this.logger.warn("EconomyCraft API is not initialised yet: {}", notReady.getMessage());
			return false;
		} catch (Throwable failure) {
			this.logger.error("EconomyCraft API is unavailable", failure);
			return false;
		}
	}

	@Override
	public long balance(UUID playerId) {
		try {
			return this.api().balances().getBalance(playerId);
		} catch (Throwable failure) {
			this.logger.error("Could not read EconomyCraft balance for {}", playerId, failure);
			return 0L;
		}
	}

	@Override
	public boolean withdraw(UUID playerId, long amount, String reason) {
		if (amount <= 0L) {
			return true;
		}
		try {
			BalanceMutationResult result = this.api().balances()
					.removeMoney(playerId, amount, new MutationSource(NAMESPACE, sanitise(reason)));
			if (!result.successful()) {
				this.logger.warn("EconomyCraft refused withdrawal of {} from {} ({}): {}",
						amount, playerId, reason, result.status());
				return false;
			}
			return true;
		} catch (Throwable failure) {
			this.logger.error("EconomyCraft withdrawal failed for {} ({})", playerId, reason, failure);
			return false;
		}
	}

	@Override
	public boolean deposit(UUID playerId, long amount, String reason) {
		if (amount <= 0L) {
			return true;
		}
		try {
			BalanceMutationResult result = this.api().balances()
					.addMoney(playerId, amount, new MutationSource(NAMESPACE, sanitise(reason)));
			if (!result.successful()) {
				this.logger.warn("EconomyCraft refused deposit of {} to {} ({}): {}",
						amount, playerId, reason, result.status());
				return false;
			}
			return true;
		} catch (Throwable failure) {
			this.logger.error("EconomyCraft deposit failed for {} ({})", playerId, reason, failure);
			return false;
		}
	}

	@Override
	public String format(long amount) {
		try {
			return this.api().formatMoney(amount);
		} catch (Throwable failure) {
			return amount + " coins";
		}
	}

	private static String sanitise(String reason) {
		if (reason == null || reason.isBlank()) {
			return "purchase";
		}
		String cleaned = reason.toLowerCase(java.util.Locale.ROOT).replace(':', '/').replace(' ', '_');
		StringBuilder builder = new StringBuilder(cleaned.length());
		for (char c : cleaned.toCharArray()) {
			if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '/' || c == '.' || c == '_' || c == '-') {
				builder.append(c);
			} else {
				builder.append('_');
			}
		}
		return builder.isEmpty() ? "purchase" : builder.toString();
	}
}
