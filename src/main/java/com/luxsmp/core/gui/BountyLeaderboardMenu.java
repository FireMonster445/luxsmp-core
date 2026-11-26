package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.util.Text;
import com.luxsmp.core.week.BountyManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Players carrying the highest active bounties. */
public final class BountyLeaderboardMenu extends LuxMenu {
	private static final int BACK = 49;

	private BountyLeaderboardMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("Bounty Leaderboard").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new BountyLeaderboardMenu(syncId, p));
	}

	@Override
	protected void build() {
		label(4, "minecraft:nether_star", Text.gold("Bounty Leaderboard"),
				Text.gray("Active bounties are claimed by whoever"),
				Text.gray("kills that player."),
				Text.gray("Weekly mode: ").copy().append(Text.white(LuxSmpCore.week == null
						? "none" : LuxSmpCore.week.mode().displayName())));

		List<BountyManager.LeaderboardEntry> entries = LuxSmpCore.bounties == null
				? List.of() : LuxSmpCore.bounties.leaderboard();
		for (int i = 0; i < Math.min(entries.size(), 45); i++) {
			BountyManager.LeaderboardEntry entry = entries.get(i);
			ItemStack icon = new ItemStack(i == 0 ? Items.GOLD_BLOCK : Items.GOLD_INGOT);
			named(icon, Text.gold("#" + (i + 1) + " " + entry.name()),
					List.of(Text.gray("Bounty: ").copy().append(Text.green(LuxSmpCore.economy == null
									? Text.formatNumber(entry.bounty()) : LuxSmpCore.economy.format(entry.bounty()))),
							Text.gray(entry.uuid())));
			set(i, icon);
		}
		if (entries.isEmpty()) {
			label(22, "minecraft:paper", Text.gold("Nobody has a bounty yet"),
					Text.gray("Bounties grow when players kill"),
					Text.gray("during PvP Week."));
		}
		backButton(BACK);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK) {
			BountyMenu.open(this.player);
		}
	}
}
