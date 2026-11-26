package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import com.luxsmp.core.week.BountyManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Claimable bounty rewards earned during PvP Week. */
public final class BountyMenu extends LuxMenu {
	private static final int INFO = 4;
	private static final int CLAIM_START = 9;
	private static final int CLAIM_SLOTS = 36;
	private static final int PREV = 45;
	private static final int NEXT = 53;
	private static final int LEADERBOARD = 47;
	private static final int BACK = 49;

	private int page;

	private BountyMenu(int syncId, ServerPlayer player, int page) {
		super(syncId, player, 6);
		this.page = Math.max(0, page);
		refresh();
	}

	public static void open(ServerPlayer player) {
		open(player, 0);
	}

	public static void open(ServerPlayer player, int page) {
		Menus.open(player, Component.literal("Bounty Rewards").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new BountyMenu(syncId, p, page));
	}

	@Override
	protected void build() {
		BountyManager bounties = LuxSmpCore.bounties;
		boolean active = LuxSmpCore.week != null && LuxSmpCore.week.pvpActive();
		List<PlayerData.BountyClaim> claims = bounties == null ? List.of() : bounties.claimable(this.player.getUUID());
		long total = bounties == null ? 0L : bounties.claimableTotal(this.player.getUUID());
		int maxPage = Math.max(0, (claims.size() - 1) / CLAIM_SLOTS);
		this.page = Math.min(this.page, maxPage);

		label(INFO, "minecraft:gold_ingot", Text.gold("Bounties"),
				Text.gray("Weekly mode: ").copy().append(Text.white(LuxSmpCore.week == null
						? "none" : LuxSmpCore.week.mode().displayName())),
				Text.gray("Claimable rewards: ").copy().append(Text.white(String.valueOf(claims.size()))),
				Text.gray("Total: ").copy().append(Text.green(LuxSmpCore.economy == null
						? Text.formatNumber(total) : LuxSmpCore.economy.format(total))),
				active ? Text.yellow("Kill players and mobs to raise your bounty")
						: Text.red("Claiming opens during PvP Week (rewards are kept)"));

		int start = this.page * CLAIM_SLOTS;
		for (int i = 0; i < CLAIM_SLOTS && start + i < claims.size(); i++) {
			PlayerData.BountyClaim claim = claims.get(start + i);
			ItemStack icon = ItemStacks.head();
			named(icon, Text.gold("Bounty: " + claim.victimName),
					List.of(Text.gray("Reward: ").copy().append(Text.green(LuxSmpCore.economy == null
									? Text.formatNumber(claim.amount) : LuxSmpCore.economy.format(claim.amount))),
							Text.gray("Source: ").copy().append(Text.white(
									BountyManager.describeKill(claim.killType))),
							Text.gray("Earned: ").copy().append(Text.white(
									Text.formatDuration(System.currentTimeMillis() - claim.createdAt) + " ago")),
							active ? Text.yellow("Click to claim")
									: Text.red("Claiming opens during PvP Week")));
			set(CLAIM_START + i, icon);
		}
		if (claims.isEmpty()) {
			label(22, "minecraft:paper", Text.gold("No claimable bounties"),
					Text.gray("Kill a player who is carrying a bounty"),
					Text.gray("during PvP Week to earn one."));
		}
		if (this.page > 0) {
			label(PREV, "minecraft:spectral_arrow", Text.gold("Previous page"));
		}
		if (this.page < maxPage) {
			label(NEXT, "minecraft:arrow", Text.gold("Next page"));
		}
		label(LEADERBOARD, "minecraft:nether_star", Text.gold("Bounty Leaderboard"),
				Text.gray("Players with the highest active bounties"),
				Text.yellow("Click to view"));
		backButton(BACK);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK) {
			MainMenu.open(this.player);
			return;
		}
		if (slot == LEADERBOARD) {
			BountyLeaderboardMenu.open(this.player);
			return;
		}
		if (slot == PREV) {
			open(this.player, Math.max(0, this.page - 1));
			return;
		}
		if (slot == NEXT) {
			open(this.player, this.page + 1);
			return;
		}
		if (slot < CLAIM_START || slot >= CLAIM_START + CLAIM_SLOTS) {
			return;
		}
		List<PlayerData.BountyClaim> claims = LuxSmpCore.bounties == null ? List.of()
				: LuxSmpCore.bounties.claimable(this.player.getUUID());
		int index = this.page * CLAIM_SLOTS + (slot - CLAIM_START);
		if (index < 0 || index >= claims.size()) {
			return;
		}
		claim(claims.get(index));
		refresh();
	}

	private void claim(PlayerData.BountyClaim claim) {
		if (LuxSmpCore.bounties == null) {
			return;
		}
		BountyManager.ClaimResult result = LuxSmpCore.bounties.claim(this.player, claim.id);
		switch (result) {
			case SUCCESS -> this.player.sendSystemMessage(Text.green("Claimed ")
					.copy().append(Text.white(LuxSmpCore.economy == null
							? Text.formatNumber(claim.amount) : LuxSmpCore.economy.format(claim.amount)))
					.copy().append(Text.green(" from " + claim.victimName + ".")));
			case MODE_INACTIVE -> this.player.sendSystemMessage(
					Text.red("Bounties can only be claimed during PvP Week."));
			case ALREADY_CLAIMED -> this.player.sendSystemMessage(
					Text.red("That bounty was already claimed."));
			case ECONOMY_UNAVAILABLE -> this.player.sendSystemMessage(
					Text.red("EconomyCraft is unavailable. Your bounty is still claimable."));
			case NOT_FOUND -> this.player.sendSystemMessage(
					Text.red("That bounty is no longer available."));
			default -> this.player.sendSystemMessage(
					Text.red("The claim failed. Your bounty is still claimable."));
		}
	}
}
