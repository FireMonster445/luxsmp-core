package com.luxsmp.core.week;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.config.WeeklyConfig;
import com.luxsmp.core.economy.EconomyManager;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.util.Text;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * PvP Week bounties.
 *
 * <p>Every kill made by a player raises that player's own active bounty (making them a target)
 * and, for player victims, turns the victim's active bounty into a claimable reward for the
 * killer. Bounties are never paid automatically: the killer claims them from /lux bounty.</p>
 *
 * <p>Exploits are blocked by only accepting direct player kills in survival, ignoring self
 * kills, ignoring a repeated death event for the same victim, and enforcing a per-pair
 * cooldown so two players cannot farm each other.</p>
 */
public final class BountyManager {
	/** Two death events for the same victim inside this window are treated as one kill. */
	private static final long DUPLICATE_WINDOW_MS = 5_000L;
	/** Claims kept per player; unclaimed rewards are always kept. */
	private static final int MAX_CLAIMS = 50;

	public enum ClaimResult {
		SUCCESS,
		NOT_FOUND,
		ALREADY_CLAIMED,
		MODE_INACTIVE,
		ECONOMY_UNAVAILABLE,
		FAILED
	}

	public record LeaderboardEntry(String uuid, String name, long bounty) {
	}

	private final DataManager data;
	private final EconomyManager economy;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private final Map<UUID, Long> recentlyCredited = new HashMap<>();

	public BountyManager(DataManager data, EconomyManager economy, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.economy = economy;
		this.logger = logger;
		this.config = config;
	}

	public WeeklyConfig.Bounties settings() {
		LuxConfig current = this.config.get();
		return current == null ? null : current.weekly.bounties;
	}

	public long bountyOf(UUID playerId) {
		if (playerId == null) {
			return 0L;
		}
		PlayerData data = this.data.players().players.get(playerId.toString());
		return data == null ? 0L : Math.max(0L, data.bounty);
	}

	/** Called from the death event for every kill made by a player. */
	public void onKill(ServerPlayer killer, LivingEntity victim) {
		WeeklyConfig.Bounties settings = settings();
		if (settings == null || killer == null || victim == null) {
			return;
		}
		if (!LuxSmpCore.week.pvpActive()) {
			return;
		}
		if (killer.getUUID().equals(victim.getUUID())) {
			return;
		}
		if (isProtected(killer)) {
			return;
		}
		boolean victimIsPlayer = victim instanceof ServerPlayer;
		if (victimIsPlayer && isProtected((ServerPlayer) victim)) {
			return;
		}
		long now = System.currentTimeMillis();
		UUID victimId = victim.getUUID();
		Long previous = this.recentlyCredited.put(victimId, now);
		if (previous != null && now - previous < DUPLICATE_WINDOW_MS) {
			this.logger.debug("Ignored a duplicate kill event for {}", victimId);
			return;
		}
		pruneRecent(now);

		String entityType = entityTypeId(victim);
		long value = settings.valueFor(entityType);
		if (value <= 0L) {
			return;
		}
		PlayerData killerData = this.data.player(killer.getUUID().toString(),
				killer.getGameProfile().name());
		ensureCollections(killerData);
		boolean farmBlocked = false;
		if (victimIsPlayer) {
			long cooldown = Math.max(0, settings.playerKillCooldownMinutes) * 60_000L;
			long last = killerData.killCooldowns.getOrDefault(victimId.toString(), 0L);
			if (cooldown > 0L && now - last < cooldown) {
				farmBlocked = true;
				killer.sendSystemMessage(Text.gray("No new bounty for killing "
						+ ((ServerPlayer) victim).getGameProfile().name()
						+ " again so soon."));
			} else {
				killerData.killCooldowns.put(victimId.toString(), now);
				pruneCooldowns(killerData, now, cooldown);
			}
		}

		if (!farmBlocked) {
			long before = killerData.bounty;
			killerData.bounty = Math.min(Math.max(0L, settings.maxBounty), Math.max(0L, before) + value);
			long gained = killerData.bounty - before;
			if (settings.announceGains && gained > 0L) {
				killer.sendSystemMessage(Text.gold("Bounty +").copy()
						.append(Text.green(Text.formatNumber(gained)))
						.copy().append(Text.gray(" — your bounty is now "))
						.copy().append(Text.white(Text.formatNumber(killerData.bounty))));
			}
		}

		if (victimIsPlayer) {
			ServerPlayer victimPlayer = (ServerPlayer) victim;
			PlayerData victimData = this.data.player(victimId.toString(),
					victimPlayer.getGameProfile().name());
			ensureCollections(victimData);
			long pool = Math.max(0L, victimData.bounty);
			if (pool > 0L) {
				victimData.bounty = 0L;
				PlayerData.BountyClaim claim = new PlayerData.BountyClaim();
				claim.id = UUID.randomUUID().toString();
				claim.victimUuid = victimId.toString();
				claim.victimName = victimPlayer.getGameProfile().name();
				claim.amount = pool;
				claim.killType = "minecraft:player";
				claim.createdAt = now;
				killerData.claims.add(0, claim);
				trimClaims(killerData);
				killer.sendSystemMessage(Text.gold("Bounty available: ").copy()
						.append(Text.white(victimPlayer.getGameProfile().name()))
						.copy().append(Text.gray(" — "))
						.copy().append(Text.green(this.economy == null ? Text.formatNumber(pool)
								: this.economy.format(pool)))
						.copy().append(Text.gray(" — claim it with /lux bounty")));
			}
		}

		this.data.markDirty();
		this.data.saveAsync();
	}

	public List<PlayerData.BountyClaim> claimable(UUID playerId) {
		PlayerData data = this.data.players().players.get(playerId.toString());
		if (data == null || data.claims == null || data.claims.isEmpty()) {
			return List.of();
		}
		List<PlayerData.BountyClaim> out = new ArrayList<>();
		for (PlayerData.BountyClaim claim : data.claims) {
			if (claim != null && !claim.claimed && claim.amount > 0L) {
				out.add(claim);
			}
		}
		return out;
	}

	public long claimableTotal(UUID playerId) {
		long total = 0L;
		for (PlayerData.BountyClaim claim : claimable(playerId)) {
			total += Math.max(0L, claim.amount);
		}
		return total;
	}

	/**
	 * Marks the claim as paid before the money is deposited, so a crash or disconnect can never
	 * pay the same bounty twice. A refused deposit puts the claim back.
	 */
	public ClaimResult claim(ServerPlayer player, String claimId) {
		if (claimId == null || claimId.isBlank()) {
			return ClaimResult.NOT_FOUND;
		}
		if (!LuxSmpCore.week.pvpActive()) {
			return ClaimResult.MODE_INACTIVE;
		}
		PlayerData data = this.data.player(player.getUUID().toString(), player.getGameProfile().name());
		ensureCollections(data);
		PlayerData.BountyClaim claim = null;
		for (PlayerData.BountyClaim candidate : data.claims) {
			if (candidate != null && claimId.equals(candidate.id)) {
				claim = candidate;
				break;
			}
		}
		if (claim == null) {
			return ClaimResult.NOT_FOUND;
		}
		if (claim.claimed) {
			return ClaimResult.ALREADY_CLAIMED;
		}
		if (claim.amount <= 0L) {
			return ClaimResult.NOT_FOUND;
		}
		if (this.economy == null || !this.economy.available()) {
			return ClaimResult.ECONOMY_UNAVAILABLE;
		}
		claim.claimed = true;
		claim.claimedAt = System.currentTimeMillis();
		this.data.markDirty();
		this.data.flushBlocking();
		if (!this.economy.depositReward(player.getUUID(), claim.amount, "bounty_claim")) {
			claim.claimed = false;
			claim.claimedAt = 0L;
			this.data.markDirty();
			this.data.flushBlocking();
			return ClaimResult.FAILED;
		}
		this.data.markDirty();
		this.data.saveAsync();
		return ClaimResult.SUCCESS;
	}

	public List<LeaderboardEntry> leaderboard() {
		WeeklyConfig.Bounties settings = settings();
		int limit = settings == null ? 10 : Math.max(1, Math.min(45, settings.leaderboardSize));
		List<LeaderboardEntry> entries = new ArrayList<>();
		for (Map.Entry<String, PlayerData> entry : this.data.players().players.entrySet()) {
			PlayerData data = entry.getValue();
			if (data == null || data.bounty <= 0L) {
				continue;
			}
			entries.add(new LeaderboardEntry(entry.getKey(),
					data.name == null || data.name.isBlank() ? "Unknown" : data.name, data.bounty));
		}
		entries.sort(Comparator.comparingLong(LeaderboardEntry::bounty).reversed());
		return entries.size() > limit ? List.copyOf(entries.subList(0, limit)) : List.copyOf(entries);
	}

	/** Older data files can deserialize missing collections as null; never assume them. */
	private static void ensureCollections(PlayerData data) {
		if (data.claims == null) {
			data.claims = new ArrayList<>();
		}
		if (data.killCooldowns == null) {
			data.killCooldowns = new java.util.LinkedHashMap<>();
		}
	}

	private static boolean isProtected(ServerPlayer player) {
		GameType mode = player.gameMode();
		return mode == GameType.CREATIVE || mode == GameType.SPECTATOR;
	}

	private static String entityTypeId(LivingEntity entity) {
		try {
			return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
		} catch (RuntimeException exception) {
			return "";
		}
	}

	private void pruneRecent(long now) {
		if (this.recentlyCredited.size() < 256) {
			return;
		}
		this.recentlyCredited.entrySet().removeIf(entry -> now - entry.getValue() > DUPLICATE_WINDOW_MS);
	}

	private static void pruneCooldowns(PlayerData data, long now, long cooldown) {
		long retention = Math.max(cooldown * 3L, 3_600_000L);
		if (data.killCooldowns.size() < 64) {
			return;
		}
		data.killCooldowns.entrySet().removeIf(entry -> now - entry.getValue() > retention);
	}

	private void trimClaims(PlayerData data) {
		if (data.claims.size() <= MAX_CLAIMS) {
			return;
		}
		for (int i = data.claims.size() - 1; i >= 0 && data.claims.size() > MAX_CLAIMS; i--) {
			PlayerData.BountyClaim claim = data.claims.get(i);
			if (claim != null && claim.claimed) {
				data.claims.remove(i);
			}
		}
	}

	/** Human readable kill description for the bounty screen. */
	public static String describeKill(String killType) {
		if (killType == null || killType.isBlank()) {
			return "Unknown";
		}
		if ("minecraft:player".equals(killType)) {
			return "Player kill";
		}
		String name = killType.contains(":") ? killType.substring(killType.indexOf(':') + 1) : killType;
		name = name.replace('_', ' ').toLowerCase(Locale.ROOT);
		StringBuilder builder = new StringBuilder();
		for (String part : name.split(" ")) {
			if (part.isEmpty()) {
				continue;
			}
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return builder.isEmpty() ? killType : builder.toString();
	}
}
