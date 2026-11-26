package com.luxsmp.core.boost;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.BoostsConfig;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.economy.EconomyManager;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.util.Text;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Timed boosts. Effect boosts are refreshed as potion effects; the XP boost multiplies
 * experience through a Mixin on {@code Player.giveExperiencePoints}, so it affects every
 * vanilla XP source that goes through that method (mining, smelting, mob kills, fishing,
 * trading and experience bottles).
 */
public final class BoostManager {
	public record ActiveBoost(BoostsConfig.BoostConfig config, long remainingMillis) {
	}

	private final DataManager data;
	private final EconomyManager economy;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private long lastRefreshAt;

	public BoostManager(DataManager data, EconomyManager economy, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.economy = economy;
		this.logger = logger;
		this.config = config;
	}

	public BoostsConfig.BoostConfig configFor(String id) {
		LuxConfig current = this.config.get();
		if (current == null || id == null) {
			return null;
		}
		for (BoostsConfig.BoostConfig boost : current.boosts.boosts) {
			if (boost.id.equalsIgnoreCase(id)) {
				return boost;
			}
		}
		return null;
	}

	public boolean purchase(ServerPlayer player, String boostId) {
		BoostsConfig.BoostConfig boost = configFor(boostId);
		if (boost == null || !boost.purchasable) {
			return false;
		}
		if (this.economy == null || !this.economy.available()) {
			player.sendSystemMessage(Text.red("The economy is unavailable right now."));
			return false;
		}
		if (!this.economy.charge(player.getUUID(), boost.price, "boost_purchase")) {
			player.sendSystemMessage(Text.red("You cannot afford that boost ("
					+ this.economy.format(boost.price) + ")."));
			return false;
		}
		if (grant(player, boostId, boost.durationMinutes) <= 0L) {
			this.economy.refund(player.getUUID(), boost.price, "boost_refund");
			return false;
		}
		return true;
	}

	/** Adds (or extends) a boost. Returns the remaining duration in millis, or 0 on failure. */
	public long grant(ServerPlayer player, String boostId, int durationMinutes) {
		BoostsConfig.BoostConfig boost = configFor(boostId);
		if (boost == null) {
			return 0L;
		}
		LuxConfig current = this.config.get();
		int minutes = durationMinutes > 0 ? durationMinutes : boost.durationMinutes;
		if (minutes <= 0) {
			return 0L;
		}
		PlayerData data = this.data.player(player.getUUID().toString(), player.getGameProfile().name());
		long now = System.currentTimeMillis();
		long currentExpiry = data.boosts.getOrDefault(boost.id, 0L);
		long base = Math.max(now, currentExpiry);
		long maxStack = (current == null ? 180 : Math.max(1, current.boosts.maxStackingMinutes)) * 60_000L;
		if (base + minutes * 60_000L - now > maxStack) {
			player.sendSystemMessage(Text.red("That boost is already stacked to its maximum duration."));
			return 0L;
		}
		long expiry = base + minutes * 60_000L;
		data.boosts.put(boost.id, expiry);
		this.data.markDirty();
		applyEffect(player, boost, Math.max(60, minutes * 60 * 20));
		player.sendSystemMessage(Text.green(boost.displayName + " active for "
				+ Text.formatDuration(expiry - now) + "."));
		return expiry - now;
	}

	public boolean isActive(UUID playerId, String boostId) {
		PlayerData data = playerData(playerId);
		if (data == null) {
			return false;
		}
		Long expiry = data.boosts.get(boostId);
		if (expiry == null) {
			return false;
		}
		if (expiry <= System.currentTimeMillis()) {
			data.boosts.remove(boostId);
			this.data.markDirty();
			return false;
		}
		return true;
	}

	public long remainingMillis(UUID playerId, String boostId) {
		PlayerData data = playerData(playerId);
		if (data == null) {
			return 0L;
		}
		Long expiry = data.boosts.get(boostId);
		if (expiry == null) {
			return 0L;
		}
		return Math.max(0L, expiry - System.currentTimeMillis());
	}

	public int activeBoostCount(UUID playerId) {
		PlayerData data = playerData(playerId);
		if (data == null) {
			return 0;
		}
		long now = System.currentTimeMillis();
		int count = 0;
		for (Long expiry : data.boosts.values()) {
			if (expiry != null && expiry > now) {
				count++;
			}
		}
		return count;
	}

	public List<ActiveBoost> active(UUID playerId) {
		List<ActiveBoost> result = new ArrayList<>();
		PlayerData data = playerData(playerId);
		LuxConfig current = this.config.get();
		if (data == null || current == null) {
			return result;
		}
		long now = System.currentTimeMillis();
		for (BoostsConfig.BoostConfig boost : current.boosts.boosts) {
			Long expiry = data.boosts.get(boost.id);
			if (expiry != null && expiry > now) {
				result.add(new ActiveBoost(boost, expiry - now));
			}
		}
		return result;
	}

	public double xpMultiplier(Player player) {
		if (player == null || this.data == null) {
			return 1.0;
		}
		PlayerData data = playerData(player.getUUID());
		LuxConfig current = this.config.get();
		if (data == null || current == null) {
			return 1.0;
		}
		long now = System.currentTimeMillis();
		double best = 1.0;
		for (BoostsConfig.BoostConfig boost : current.boosts.boosts) {
			if (boost.xpMultiplier <= 1.0) {
				continue;
			}
			Long expiry = data.boosts.get(boost.id);
			if (expiry != null && expiry > now) {
				best = Math.max(best, boost.xpMultiplier);
			}
		}
		return best;
	}

	public void tick(MinecraftServer server) {
		LuxConfig current = this.config.get();
		if (current == null) {
			return;
		}
		long now = System.currentTimeMillis();
		long interval = Math.max(1, current.boosts.refreshIntervalSeconds) * 1000L;
		if (now - this.lastRefreshAt < interval) {
			return;
		}
		this.lastRefreshAt = now;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			PlayerData data = playerData(player.getUUID());
			if (data == null || data.boosts.isEmpty()) {
				continue;
			}
			List<String> expired = new ArrayList<>();
			for (var entry : new ArrayList<>(data.boosts.entrySet())) {
				BoostsConfig.BoostConfig boost = configFor(entry.getKey());
				if (boost == null) {
					continue;
				}
				if (entry.getValue() <= now) {
					expired.add(boost.id);
					data.boosts.remove(boost.id);
					continue;
				}
				if (!boost.effect.isBlank()) {
					applyEffect(player, boost, (int) (interval / 1000L * 20 + 40));
				}
			}
			if (!expired.isEmpty()) {
				this.data.markDirty();
				for (String id : expired) {
					BoostsConfig.BoostConfig boost = configFor(id);
					player.sendSystemMessage(Text.gray((boost == null ? id : boost.displayName) + " has expired."));
				}
			}
		}
	}

	private void applyEffect(ServerPlayer player, BoostsConfig.BoostConfig boost, int ticks) {
		if (boost.effect == null || boost.effect.isBlank() || ticks <= 0) {
			return;
		}
		Holder<MobEffect> effect = effectHolder(boost.effect);
		if (effect == null) {
			return;
		}
		player.addEffect(new MobEffectInstance(effect, ticks, Math.max(0, boost.amplifier), false, true));
	}

	private Holder<MobEffect> effectHolder(String id) {
		String normalised = id.toLowerCase(Locale.ROOT);
		return switch (normalised) {
			case "minecraft:haste" -> MobEffects.HASTE;
			case "minecraft:speed" -> MobEffects.SPEED;
			case "minecraft:night_vision" -> MobEffects.NIGHT_VISION;
			case "minecraft:strength" -> MobEffects.STRENGTH;
			case "minecraft:regeneration" -> MobEffects.REGENERATION;
			case "minecraft:water_breathing" -> MobEffects.WATER_BREATHING;
			case "minecraft:fire_resistance" -> MobEffects.FIRE_RESISTANCE;
			default -> {
				try {
					MobEffect effect = BuiltInRegistries.MOB_EFFECT.getValue(Identifier.parse(normalised));
					yield effect == null ? null : BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
				} catch (RuntimeException exception) {
					this.logger.warn("Unknown boost effect '{}' in configuration", id);
					yield null;
				}
			}
		};
	}

	private PlayerData playerData(UUID playerId) {
		if (this.data == null || playerId == null) {
			return null;
		}
		return this.data.players().players.get(playerId.toString());
	}
}
