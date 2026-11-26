package com.luxsmp.core.week;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.util.Text;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Announces the weekly mode in the middle of the screen.
 *
 * <p>Joining players see the banner one second after the connection settles, because title
 * packets sent while the client is still loading the world are dropped. Farming Week plays an
 * experience orb pickup; PvP Week plays an anvil landing.</p>
 */
public final class WeeklyAnnouncer {
	/** Ticks to wait after JOIN before sending, so the client has a world to draw into. */
	private static final int JOIN_DELAY_TICKS = 20;

	private final Map<UUID, Integer> pending = new HashMap<>();

	/** Queues the join banner for one player. */
	public void schedule(ServerPlayer player) {
		if (player != null) {
			this.pending.put(player.getUUID(), JOIN_DELAY_TICKS);
		}
	}

	public void tick(MinecraftServer server) {
		if (this.pending.isEmpty() || server == null) {
			return;
		}
		Iterator<Map.Entry<UUID, Integer>> iterator = this.pending.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, Integer> entry = iterator.next();
			int left = entry.getValue() - 1;
			if (left > 0) {
				entry.setValue(left);
				continue;
			}
			iterator.remove();
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player != null) {
				announce(player);
			}
		}
	}

	/** Sends the banner right away; does nothing when no mode is active. */
	public void announce(ServerPlayer player) {
		WeeklyMode mode = mode();
		if (player == null || mode == WeeklyMode.NONE) {
			return;
		}
		boolean farming = mode.farming();
		Component title = farming ? Text.gold("FARMING WEEK") : Text.red("PVP WEEK");
		Component subtitle = farming
				? Text.white("Open: ").append(Text.green("Black Market, Machines & /shop"))
						.append(Text.gray("   |   ")).append(Text.red("Closed: Bounties & Duels"))
				: Text.white("Open: ").append(Text.green("Bounties & Duels"))
						.append(Text.gray("   |   ")).append(Text.red("Closed: Markets & /shop"));
		player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 90, 20));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
		play(player, farming ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.ANVIL_LAND);
	}

	/** Re-announces the current mode to everybody online, used when an admin switches it. */
	public void announceAll(MinecraftServer server) {
		if (server == null || mode() == WeeklyMode.NONE) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			announce(player);
		}
	}

	public void clear() {
		this.pending.clear();
	}

	private static WeeklyMode mode() {
		return LuxSmpCore.week == null ? WeeklyMode.NONE : LuxSmpCore.week.mode();
	}

	private static void play(ServerPlayer player, SoundEvent sound) {
		player.connection.send(new ClientboundSoundPacket(
				BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS,
				player.getX(), player.getY(), player.getZ(), 1.0F, 1.0F,
				player.getRandom().nextLong()));
	}
}
