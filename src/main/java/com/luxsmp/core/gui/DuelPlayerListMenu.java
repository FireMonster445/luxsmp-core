package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Picks an online opponent for a duel. */
public final class DuelPlayerListMenu extends LuxMenu {
	private static final int BACK = 49;

	private final List<ServerPlayer> players = new ArrayList<>();

	private DuelPlayerListMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("Choose an Opponent").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new DuelPlayerListMenu(syncId, p));
	}

	@Override
	protected void build() {
		this.players.clear();
		var server = this.player.level().getServer();
		if (server != null) {
			for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
				if (!candidate.getUUID().equals(this.player.getUUID())) {
					this.players.add(candidate);
				}
			}
		}
		boolean active = LuxSmpCore.week != null && LuxSmpCore.week.pvpActive();
		label(4, "minecraft:iron_sword", Text.gold("Player Duels"),
				Text.gray("Weekly mode: ").copy().append(Text.white(LuxSmpCore.week == null
						? "none" : LuxSmpCore.week.mode().displayName())),
				Text.gray("Winner takes both stakes"),
				active ? Text.yellow("Click a player to build a challenge")
						: Text.red("Duels open during PvP Week"));

		for (int i = 0; i < Math.min(this.players.size(), 36); i++) {
			ServerPlayer candidate = this.players.get(i);
			ItemStack head = ItemStacks.head();
			named(head, Text.gold(candidate.getGameProfile().name()),
					List.of(Text.gray("Click to challenge"),
							Text.gray("Balance: ").copy().append(Text.white(LuxSmpCore.economy == null
									? "unavailable" : LuxSmpCore.economy.format(
									LuxSmpCore.economy.balance(candidate.getUUID()))))));
			set(9 + i, head);
		}
		if (this.players.isEmpty()) {
			label(22, "minecraft:paper", Text.gold("Nobody else is online"),
					Text.gray("A duel needs two players."));
		}
		backButton(BACK);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK) {
			MainMenu.open(this.player);
			return;
		}
		int index = slot - 9;
		if (index < 0 || index >= this.players.size()) {
			return;
		}
		ServerPlayer target = this.players.get(index);
		DuelMenu.open(this.player, target.getUUID(), target.getGameProfile().name());
	}
}
