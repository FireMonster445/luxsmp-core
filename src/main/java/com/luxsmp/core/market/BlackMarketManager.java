package com.luxsmp.core.market;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.config.MarketConfig;
import com.luxsmp.core.economy.EconomyManager;
import com.luxsmp.core.reward.RewardService;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.storage.Stores;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Rotating offers. The rotation index is derived from the wall clock and persisted, so a
 * restart never resets stock or rotates early.
 */
public final class BlackMarketManager {
	public enum Result {
		SUCCESS,
		NOT_FOUND,
		OUT_OF_STOCK,
		INSUFFICIENT_FUNDS,
		UNAVAILABLE,
		MODE_LOCKED,
		FAILED
	}

	public record OfferState(MarketConfig.OfferConfig config, int stock) {
		public boolean unlimited() {
			return this.stock < 0;
		}
	}

	private final DataManager data;
	private final EconomyManager economy;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private List<OfferState> offers = List.of();
	private long rotationIndex = Long.MIN_VALUE;

	public BlackMarketManager(DataManager data, EconomyManager economy, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.economy = economy;
		this.logger = logger;
		this.config = config;
	}

	public void init() {
		refreshIfNeeded();
	}

	/** Rebuilds the offer list after a configuration reload without resetting stock. */
	public synchronized void reload() {
		this.rotationIndex = Long.MIN_VALUE;
		refreshIfNeeded();
	}

	public synchronized void refreshIfNeeded() {
		LuxConfig current = this.config.get();
		if (current == null) {
			return;
		}
		long period = Math.max(1, current.market.rotationHours) * 3_600_000L;
		long index = System.currentTimeMillis() / period;
		Stores.MarketStore store = this.data.market();
		if (index != this.rotationIndex) {
			this.rotationIndex = index;
			if (store.rotationIndex != index) {
				store.rotationIndex = index;
				store.rotationStartedAt = index * period;
				store.stock.clear();
				store.soldTotals.clear();
				this.data.markDirty();
			}
			buildOffers(current, index, store);
		}
	}

	private void buildOffers(LuxConfig current, long index, Stores.MarketStore store) {
		List<MarketConfig.OfferConfig> pool = new ArrayList<>();
		for (MarketConfig.OfferConfig offer : current.market.offers) {
			if (offer != null && offer.enabled) {
				pool.add(offer);
			}
		}
		// Deterministic per rotation, independent of JVM restarts.
		Collections.shuffle(pool, new Random(index));
		int take = Math.min(current.market.offersPerRotation, pool.size());
		List<OfferState> built = new ArrayList<>(take);
		for (int i = 0; i < take; i++) {
			MarketConfig.OfferConfig offer = pool.get(i);
			int stock;
			if (offer.stock < 0) {
				stock = -1;
			} else {
				stock = store.stock.computeIfAbsent(offer.id, key -> Math.max(0, offer.stock));
			}
			built.add(new OfferState(offer, stock));
		}
		this.offers = List.copyOf(built);
		this.logger.debug("Black market rotation {} now offers {} items", index, built.size());
	}

	public synchronized List<OfferState> offers() {
		refreshIfNeeded();
		return this.offers;
	}

	public long rotationIndex() {
		return this.rotationIndex;
	}

	public long millisUntilRotation() {
		LuxConfig current = this.config.get();
		if (current == null) {
			return 0L;
		}
		long period = Math.max(1, current.market.rotationHours) * 3_600_000L;
		long now = System.currentTimeMillis();
		return period - (now % period);
	}

	public synchronized Result purchase(ServerPlayer player, String offerId) {
		if (LuxSmpCore.week == null || !LuxSmpCore.week.farmingActive()) {
			return Result.MODE_LOCKED;
		}
		refreshIfNeeded();
		OfferState target = null;
		for (OfferState state : this.offers) {
			if (state.config().id.equals(offerId)) {
				target = state;
				break;
			}
		}
		if (target == null) {
			return Result.NOT_FOUND;
		}
		if (!target.unlimited() && target.stock() <= 0) {
			return Result.OUT_OF_STOCK;
		}
		if (this.economy == null || !this.economy.available()) {
			return Result.UNAVAILABLE;
		}
		MarketConfig.OfferConfig offer = target.config();
		if (!this.economy.charge(player.getUUID(), offer.price, "market_purchase")) {
			return Result.INSUFFICIENT_FUNDS;
		}
		boolean granted = RewardService.grant(player, offer.reward.type, offer.reward.id,
				Math.max(1, offer.reward.amount));
		if (!granted) {
			if (this.economy.shouldRefundOnFailure()) {
				this.economy.refund(player.getUUID(), offer.price, "market_refund");
			}
			return Result.FAILED;
		}
		if (!target.unlimited()) {
			int remaining = Math.max(0, target.stock() - 1);
			this.data.market().stock.put(offer.id, remaining);
			this.data.market().soldTotals.merge(offer.id, 1L, Long::sum);
		}
		this.data.markDirty();
		this.data.saveAsync();
		return Result.SUCCESS;
	}
}
