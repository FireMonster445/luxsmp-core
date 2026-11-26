package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.ConsumablesConfig;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Destination picker for the teleport token. */
public final class TeleportMenu extends LuxMenu {
	private static final int HOME = 11;
	private static final int SPAWN = 13;
	private static final int BACK = 49;
	private static final int MAIN = 53;

	private final InteractionHand hand;

	private TeleportMenu(int syncId, ServerPlayer player, InteractionHand hand) {
		super(syncId, player, 3);
		this.hand = hand;
		refresh();
	}

	public static void open(ServerPlayer player, InteractionHand hand) {
		Menus.open(player, Component.literal("Teleport Token").withStyle(ChatFormatting.GOLD),
				3, (syncId, p, rows) -> new TeleportMenu(syncId, p, hand));
	}

	@Override
	protected void build() {
		ConsumablesConfig.TokenConfig token = LuxSmpCore.consumables == null
				? null : LuxSmpCore.consumables.configFor("teleport_token");
		PlayerData data = LuxSmpCore.data.player(this.player.getUUID().toString(),
				this.player.getGameProfile().name());
		boolean homeAllowed = token == null || token.destinations.contains("HOME");
		label(HOME, "minecraft:red_bed", Text.gold("Teleport home"),
				homeAllowed && data.home != null
						? Text.gray(data.home.dimension + " at " + String.format("%.0f, %.0f, %.0f",
						data.home.x, data.home.y, data.home.z))
						: (homeAllowed ? Text.red("No home set (use /lux sethome)")
						: Text.red("Home is disabled for this token")),
				homeAllowed && data.home != null ? Text.yellow("Click to teleport") : Text.darkGray("Unavailable"));
		label(SPAWN, "minecraft:compass", Text.gold("Teleport to spawn"),
				token == null || token.destinations.contains("SPAWN")
						? Text.gray("Return to the world spawn")
						: Text.red("Spawn is disabled for this token"),
				token == null || token.destinations.contains("SPAWN")
						? Text.yellow("Click to teleport") : Text.darkGray("Unavailable"));
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK || slot == MAIN) {
			MainMenu.open(this.player);
			return;
		}
		if (slot != HOME && slot != SPAWN) {
			return;
		}
		if (LuxSmpCore.consumables == null
				|| !LuxSmpCore.consumables.isHolding(this.player, this.hand, "teleport_token")) {
			this.player.sendSystemMessage(Text.red("You are no longer holding the teleport token."));
			MainMenu.open(this.player);
			return;
		}
		ConsumablesConfig.TokenConfig token = LuxSmpCore.consumables.configFor("teleport_token");
		if (token == null || !token.enabled) {
			this.player.sendSystemMessage(Text.red("Teleport tokens are disabled."));
			return;
		}
		boolean success = slot == HOME ? teleportHome(token) : teleportSpawn(token);
		if (success) {
			LuxSmpCore.consumables.consume(this.player, this.hand);
		}
	}

	private boolean teleportHome(ConsumablesConfig.TokenConfig token) {
		PlayerData data = LuxSmpCore.data.player(this.player.getUUID().toString(),
				this.player.getGameProfile().name());
		if (data.home == null) {
			this.player.sendSystemMessage(Text.red("You have not set a home yet. Use /lux sethome."));
			return false;
		}
		Identifier id;
		try {
			id = Identifier.parse(data.home.dimension);
		} catch (RuntimeException exception) {
			this.player.sendSystemMessage(Text.red("Your saved home has an invalid dimension."));
			return false;
		}
		if (isBlocked(token, id.toString())) {
			this.player.sendSystemMessage(Text.red("Teleporting to that world is blocked by the server."));
			return false;
		}
		ServerLevel level = this.player.level().getServer() == null ? null
				: this.player.level().getServer().getLevel(ResourceKey.create(
				net.minecraft.core.registries.Registries.DIMENSION, id));
		if (level == null) {
			this.player.sendSystemMessage(Text.red("Your home world is not loaded."));
			return false;
		}
		boolean moved = this.player.teleportTo(level, data.home.x, data.home.y, data.home.z,
				Set.<Relative>of(), data.home.yaw, data.home.pitch, false);
		if (!moved) {
			this.player.sendSystemMessage(Text.red("The teleport failed. The token was not consumed."));
			return false;
		}
		this.player.sendSystemMessage(Text.green("Teleported home."));
		MainMenu.open(this.player);
		return true;
	}

	private boolean teleportSpawn(ConsumablesConfig.TokenConfig token) {
		if (this.player.level().getServer() == null) {
			return false;
		}
		ServerLevel overworld = this.player.level().getServer().getLevel(Level.OVERWORLD);
		if (overworld == null) {
			return false;
		}
		if (isBlocked(token, overworld.dimension().identifier().toString())) {
			this.player.sendSystemMessage(Text.red("Teleporting to that world is blocked by the server."));
			return false;
		}
		BlockPos spawn = overworld.getRespawnData().pos();
		boolean moved = this.player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY() + 1.0,
				spawn.getZ() + 0.5, Set.<Relative>of(), this.player.getYRot(), 0.0f, false);
		if (!moved) {
			this.player.sendSystemMessage(Text.red("The teleport failed. The token was not consumed."));
			return false;
		}
		this.player.sendSystemMessage(Text.green("Teleported to spawn."));
		MainMenu.open(this.player);
		return true;
	}

	private static boolean isBlocked(ConsumablesConfig.TokenConfig token, String world) {
		for (String blocked : token.blockedWorlds) {
			if (blocked != null && blocked.equalsIgnoreCase(world)) {
				return true;
			}
		}
		return false;
	}
}
