package com.luxsmp.core.cosmetic;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.CosmeticsConfig.CosmeticConfig;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.util.Text;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Purely visual cosmetics: particle auras, chat/tab titles and one-shot join, kill and
 * victory effects. Everything is sent through vanilla packets, so a vanilla client sees
 * it without installing anything.
 */
public final class CosmeticManager {
	private final DataManager data;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private long lastParticleTick;

	public CosmeticManager(DataManager data, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.logger = logger;
		this.config = config;
	}

	public List<CosmeticConfig> all() {
		LuxConfig current = this.config.get();
		return current == null ? List.of() : current.cosmetics.cosmetics;
	}

	public CosmeticConfig configFor(String id) {
		if (id == null) {
			return null;
		}
		for (CosmeticConfig cosmetic : all()) {
			if (cosmetic.id.equalsIgnoreCase(id)) {
				return cosmetic;
			}
		}
		return null;
	}

	public List<CosmeticConfig> byType(String type) {
		List<CosmeticConfig> result = new ArrayList<>();
		for (CosmeticConfig cosmetic : all()) {
			if (cosmetic.type.equalsIgnoreCase(type)) {
				result.add(cosmetic);
			}
		}
		return result;
	}

	public boolean unlock(ServerPlayer player, String cosmeticId, String source) {
		CosmeticConfig cosmetic = configFor(cosmeticId);
		if (cosmetic == null) {
			return false;
		}
		PlayerData data = playerData(player);
		if (data.ownsCosmetic(cosmetic.id)) {
			return false;
		}
		long expiry = cosmetic.durationHours > 0
				? System.currentTimeMillis() + cosmetic.durationHours * 3_600_000L : 0L;
		data.addCosmetic(cosmetic.id, expiry);
		this.data.markDirty();
		player.sendSystemMessage(Text.green("Unlocked cosmetic: " + cosmetic.displayName
				+ (expiry > 0L ? " (temporary)" : "")));
		return true;
	}

	public boolean owns(UUID playerId, String cosmeticId) {
		PlayerData data = playerData(playerId);
		return data != null && data.ownsCosmetic(cosmeticId);
	}

	public String equipped(UUID playerId, String type) {
		PlayerData data = playerData(playerId);
		return data == null ? null : data.equipped.get(type);
	}

	public boolean equip(ServerPlayer player, String cosmeticId) {
		CosmeticConfig cosmetic = configFor(cosmeticId);
		if (cosmetic == null || !owns(player.getUUID(), cosmetic.id)) {
			player.sendSystemMessage(Text.red("You do not own that cosmetic."));
			return false;
		}
		PlayerData data = playerData(player);
		String previous = data.equipped.put(cosmetic.type.toUpperCase(Locale.ROOT), cosmetic.id);
		if (previous != null && !previous.equals(cosmetic.id)) {
			CosmeticConfig old = configFor(previous);
			if (old != null && "TITLE".equalsIgnoreCase(old.type)) {
				clearTitle(player);
			}
		}
		this.data.markDirty();
		if ("TITLE".equalsIgnoreCase(cosmetic.type)) {
			applyTitle(player, cosmetic);
		}
		player.sendSystemMessage(Text.green("Equipped " + cosmetic.displayName + "."));
		return true;
	}

	public void unequip(ServerPlayer player, String type) {
		PlayerData data = playerData(player);
		String removed = data.equipped.remove(type.toUpperCase(Locale.ROOT));
		if (removed == null) {
			return;
		}
		CosmeticConfig cosmetic = configFor(removed);
		if (cosmetic != null && "TITLE".equalsIgnoreCase(cosmetic.type)) {
			clearTitle(player);
		}
		this.data.markDirty();
		player.sendSystemMessage(Text.gray("Cosmetic unequipped."));
	}

	public void preview(ServerPlayer player, String cosmeticId) {
		CosmeticConfig cosmetic = configFor(cosmeticId);
		if (cosmetic == null) {
			return;
		}
		switch (cosmetic.type.toUpperCase(Locale.ROOT)) {
			case "PARTICLE" -> emit(player, cosmetic, 12);
			case "TITLE" -> player.sendSystemMessage(Text.gold("Title preview: ")
					.copy().append(Text.legacy(cosmetic.title + " " + player.getGameProfile().name())));
			case "JOIN_EFFECT", "KILL_EFFECT", "VICTORY_EFFECT" -> emit(player, cosmetic, 20);
			default -> {
			}
		}
		player.sendSystemMessage(Text.gray("Previewing " + cosmetic.displayName + "."));
	}

	public void tick(MinecraftServer server) {
		LuxConfig current = this.config.get();
		if (current == null) {
			return;
		}
		long now = System.currentTimeMillis();
		long interval = Math.max(5, current.cosmetics.particleIntervalTicks) * 50L;
		if (now - this.lastParticleTick < interval) {
			return;
		}
		this.lastParticleTick = now;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			PlayerData data = playerData(player);
			if (data == null || data.equipped.isEmpty()) {
				continue;
			}
			String id = data.equipped.get("PARTICLE");
			if (id == null) {
				continue;
			}
			CosmeticConfig cosmetic = configFor(id);
			if (cosmetic != null && data.ownsCosmetic(id)) {
				emit(player, cosmetic, 2);
			}
		}
	}

	public void onJoin(ServerPlayer player) {
		PlayerData data = playerData(player);
		if (data == null) {
			return;
		}
		String title = data.equipped.get("TITLE");
		if (title != null) {
			CosmeticConfig cosmetic = configFor(title);
			if (cosmetic != null && data.ownsCosmetic(title)) {
				applyTitle(player, cosmetic);
			} else {
				data.equipped.remove("TITLE");
			}
		}
		String join = data.equipped.get("JOIN_EFFECT");
		if (join != null) {
			CosmeticConfig cosmetic = configFor(join);
			if (cosmetic != null && data.ownsCosmetic(join)) {
				emit(player, cosmetic, 25);
			}
		}
	}

	public void onQuit(ServerPlayer player) {
		clearTitle(player);
	}

	public void onKill(ServerPlayer killer, LivingEntity victim) {
		PlayerData data = playerData(killer);
		if (data == null) {
			return;
		}
		String kill = data.equipped.get("KILL_EFFECT");
		if (kill != null) {
			CosmeticConfig cosmetic = configFor(kill);
			if (cosmetic != null && data.ownsCosmetic(kill)) {
				emitAt(killer, cosmetic, victim.getX(), victim.getY(), victim.getZ(), 20);
			}
		}
		if (victim instanceof ServerPlayer) {
			String victory = data.equipped.get("VICTORY_EFFECT");
			if (victory != null) {
				CosmeticConfig cosmetic = configFor(victory);
				if (cosmetic != null && data.ownsCosmetic(victory)) {
					emitAt(killer, cosmetic, victim.getX(), victim.getY() + 1.0, victim.getZ(), 30);
				}
			}
		}
	}

	private void emit(ServerPlayer player, CosmeticConfig cosmetic, int count) {
		emitAt(player, cosmetic, player.getX(), player.getY() + 1.0, player.getZ(), count);
	}

	private void emitAt(ServerPlayer player, CosmeticConfig cosmetic, double x, double y, double z, int count) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		ParticleOptions options = particle(cosmetic.particle);
		if (options == null) {
			return;
		}
		int limit = this.config.get() == null ? 4 : this.config.get().cosmetics.maxParticlesPerEmission;
		int particles = Math.max(1, Math.min(count, limit * 5));
		level.sendParticles(options, x, y, z, particles, 0.35, 0.45, 0.35, 0.01);
	}

	private ParticleOptions particle(String id) {
		try {
			ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.getValue(Identifier.parse(id));
			if (type instanceof ParticleOptions options) {
				return options;
			}
		} catch (RuntimeException exception) {
			this.logger.warn("Invalid cosmetic particle '{}'", id);
		}
		return null;
	}

	private void applyTitle(ServerPlayer player, CosmeticConfig cosmetic) {
		try {
			Scoreboard scoreboard = player.level().getServer().getScoreboard();
			String teamName = teamName(cosmetic.id);
			PlayerTeam team = scoreboard.getPlayerTeam(teamName);
			if (team == null) {
				team = scoreboard.addPlayerTeam(teamName);
			}
			team.setPlayerPrefix(Text.legacy(cosmetic.title));
			scoreboard.removePlayerFromTeam(player.getScoreboardName());
			scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
		} catch (RuntimeException exception) {
			this.logger.warn("Could not apply title cosmetic {}", cosmetic.id, exception);
		}
	}

	private void clearTitle(ServerPlayer player) {
		try {
			Scoreboard scoreboard = player.level().getServer().getScoreboard();
			PlayerTeam team = scoreboard.getPlayersTeam(player.getScoreboardName());
			if (team != null && team.getName().startsWith("lux")) {
				scoreboard.removePlayerFromTeam(player.getScoreboardName(), team);
			}
		} catch (RuntimeException exception) {
			this.logger.warn("Could not clear title for {}", player.getGameProfile().name(), exception);
		}
	}

	private String teamName(String cosmeticId) {
		int hash = Math.abs(cosmeticId.hashCode());
		return ("luxt" + Integer.toString(hash, 36));
	}

	private PlayerData playerData(ServerPlayer player) {
		return this.data.player(player.getUUID().toString(), player.getGameProfile().name());
	}

	private PlayerData playerData(UUID playerId) {
		return this.data == null ? null : this.data.players().players.get(playerId.toString());
	}
}
