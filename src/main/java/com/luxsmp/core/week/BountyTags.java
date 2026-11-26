package com.luxsmp.core.week;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.util.Text;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Floating bounty label above every player who has one, shown only during PvP Week.
 *
 * <p>Vanilla cannot change another player's name tag, so each label is an invisible, silent
 * armour stand carrying a custom name and following its player every tick. The stand shares the
 * player's position, so {@code BountyLabelPickMixin} reports it as not pickable and it can never
 * become the target of the player's own attack or right-click. Labels are removed when the
 * bounty is paid, the player leaves or the weekly mode changes, and any left behind by a crash
 * are swept at server start.</p>
 */
public final class BountyTags {
	/** Marker tag so leftovers from an unclean shutdown can be recognised and removed. */
	public static final String TAG = "luxsmp_bounty_label";
	/**
	 * An armour stand draws its own name tag about 2.5 blocks above its feet, so the stand sits
	 * at the player's waist to leave the bounty label just above the player's name tag.
	 */
	private static final double STAND_OFFSET = 0.5D;

	private final Map<UUID, ArmorStand> labels = new HashMap<>();
	private final Map<UUID, Long> shown = new HashMap<>();

	public void tick(MinecraftServer server) {
		if (server == null) {
			return;
		}
		boolean pvp = LuxSmpCore.week != null && LuxSmpCore.week.pvpActive();
		Set<UUID> online = new HashSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			UUID id = player.getUUID();
			online.add(id);
			long bounty = pvp && LuxSmpCore.bounties != null
					? LuxSmpCore.bounties.bountyOf(id) : 0L;
			ArmorStand label = this.labels.get(id);
			if (bounty <= 0L) {
				if (label != null) {
					remove(id);
				}
				continue;
			}
			if (label != null && (label.isRemoved() || label.level() != player.level())) {
				remove(id);
				label = null;
			}
			if (label == null) {
				label = spawn(player, bounty);
				if (label == null) {
					continue;
				}
				this.labels.put(id, label);
			} else if (this.shown.getOrDefault(id, -1L) != bounty) {
				this.shown.put(id, bounty);
				label.setCustomName(label(bounty));
			}
			label.setPos(player.getX(), player.getY() + STAND_OFFSET, player.getZ());
		}
		if (this.labels.size() > online.size()) {
			Iterator<UUID> iterator = this.labels.keySet().iterator();
			while (iterator.hasNext()) {
				UUID id = iterator.next();
				if (online.contains(id)) {
					continue;
				}
				this.labels.get(id).discard();
				this.shown.remove(id);
				iterator.remove();
			}
		}
	}

	public void remove(UUID id) {
		ArmorStand label = this.labels.remove(id);
		this.shown.remove(id);
		if (label != null) {
			label.discard();
		}
	}

	public void clear() {
		for (ArmorStand label : this.labels.values()) {
			label.discard();
		}
		this.labels.clear();
		this.shown.clear();
	}

	public int activeLabels() {
		return this.labels.size();
	}

	/** Removes labels a previous session failed to clean up, before any player joins. */
	public static void sweep(MinecraftServer server) {
		if (server == null) {
			return;
		}
		int removed = 0;
		for (ServerLevel level : server.getAllLevels()) {
			for (Entity entity : level.getAllEntities()) {
				if (entity instanceof ArmorStand stand && stand.entityTags().contains(TAG)) {
					stand.discard();
					removed++;
				}
			}
		}
		if (removed > 0) {
			LuxSmpCore.LOGGER.info("Removed {} leftover bounty label(s) from the previous session",
					removed);
		}
	}

	private ArmorStand spawn(ServerPlayer player, long bounty) {
		if (!(player.level() instanceof ServerLevel level)) {
			return null;
		}
		ArmorStand label = new ArmorStand(EntityTypes.ARMOR_STAND, level);
		label.setPos(player.getX(), player.getY() + STAND_OFFSET, player.getZ());
		label.setInvisible(true);
		label.setNoGravity(true);
		label.setSilent(true);
		label.setNoBasePlate(true);
		label.setPermanentlyInvulnerable(true);
		label.setCustomName(label(bounty));
		label.setCustomNameVisible(true);
		label.addTag(TAG);
		if (!level.addFreshEntity(label)) {
			return null;
		}
		this.shown.put(player.getUUID(), bounty);
		return label;
	}

	private static Component label(long bounty) {
		String money = LuxSmpCore.economy == null ? Text.formatNumber(bounty)
				: LuxSmpCore.economy.format(bounty);
		return Text.gold("Bounty ").copy().append(Text.white(money));
	}
}
