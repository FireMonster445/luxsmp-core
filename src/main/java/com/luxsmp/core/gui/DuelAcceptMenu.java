package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.WeeklyConfig;
import com.luxsmp.core.duel.DuelManager;
import com.luxsmp.core.storage.Stores;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Review and answer a pending duel challenge, optionally adding your own item stake. */
public final class DuelAcceptMenu extends LuxMenu {
	private static final int INFO = 4;
	private static final int ITEMS = 13;
	private static final int ACCEPT = 11;
	private static final int DECLINE = 15;
	private static final int BACK = 49;

	private final String challengerName;

	private DuelAcceptMenu(int syncId, ServerPlayer player, String challengerName) {
		super(syncId, player, 3);
		this.challengerName = challengerName;
		refresh();
	}

	public static void open(ServerPlayer player, String challengerName) {
		Menus.open(player, Component.literal("Duel: " + challengerName).withStyle(ChatFormatting.GOLD),
				3, (syncId, p, rows) -> new DuelAcceptMenu(syncId, p, challengerName));
	}

	@Override
	protected void build() {
		DuelManager duels = LuxSmpCore.duels;
		DuelManager.WagerDraft draft = duels == null ? new DuelManager.WagerDraft()
				: duels.draft(this.player.getUUID());
		Stores.DuelRecord record = duels == null ? null
				: duels.pendingChallenge(this.player.getUUID(), this.challengerName);
		WeeklyConfig.Duels settings = duels == null ? null : duels.settings();
		boolean active = LuxSmpCore.week != null && LuxSmpCore.week.pvpActive();
		long money = record == null ? 0L : Math.max(0L, record.proposedMoney);

		if (record == null) {
			label(INFO, "minecraft:barrier", Text.red("No pending challenge"),
					Text.gray("Ask " + this.challengerName + " to send the invitation again."));
			label(BACK, "minecraft:arrow", Text.gold("Back"), Text.gray("Return to the main menu"));
			return;
		}

		label(INFO, "minecraft:paper", Text.gold("Duel from " + record.challengerName),
				Text.gray("Money each side: ").copy().append(Text.green(money <= 0L
						? "none" : format(money))),
				Text.gray("Their item stacks: ").copy().append(Text.white(
						String.valueOf(record.challengerRequested.size()))),
				Text.gray("Your item stacks: ").copy().append(Text.white(
						String.valueOf(draft.items.size()))),
				active ? Text.yellow("Winner takes both stakes")
						: Text.red("Duels only run during PvP Week"));

		label(ITEMS, "minecraft:chest", Text.gold("Your item stake"),
				Text.gray("Add stacks from your inventory"),
				Text.gray("They are reserved only when you accept"),
				Text.yellow("Click to choose"));

		ItemStack accept = new ItemStack(Items.CONCRETE.pick(DyeColor.LIME));
		named(accept, Text.green("Accept duel").withStyle(ChatFormatting.BOLD),
				List.of(Text.gray("Reserves ").copy().append(Text.white(money <= 0L
								? "your item stake only" : format(money) + " and your item stake")),
						Text.gray("Maximum wager: ").copy().append(Text.white(format(
								settings == null ? 0L : settings.maxMoneyWager))),
						active ? Text.yellow("Click to start") : Text.red("PvP Week is not active")));
		set(ACCEPT, accept);

		ItemStack decline = new ItemStack(Items.CONCRETE.pick(DyeColor.RED));
		named(decline, Text.red("Decline"), List.of(Text.gray("Nothing is reserved")));
		set(DECLINE, decline);

		label(BACK, "minecraft:arrow", Text.gold("Back"), Text.gray("Return to the main menu"));
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		DuelManager duels = LuxSmpCore.duels;
		if (duels == null) {
			return;
		}
		switch (slot) {
			case ITEMS -> DuelItemSelectMenu.open(this.player, "Your duel stake",
					() -> open(this.player, this.challengerName));
			case DECLINE -> {
				duels.decline(this.player, this.challengerName);
				this.player.sendSystemMessage(Text.gray("Duel declined."));
				MainMenu.open(this.player);
			}
			case ACCEPT -> accept(duels);
			case BACK -> MainMenu.open(this.player);
			default -> {
			}
		}
	}

	private void accept(DuelManager duels) {
		DuelManager.WagerDraft draft = duels.draft(this.player.getUUID());
		DuelManager.AcceptResult result = duels.accept(this.player, this.challengerName,
				List.copyOf(draft.items));
		switch (result) {
			case SUCCESS -> {
				this.player.closeContainer();
				return;
			}
			case MODE_INACTIVE -> this.player.sendSystemMessage(Text.red("Duels only run during PvP Week."));
			case NO_CHALLENGE -> this.player.sendSystemMessage(Text.red("That challenge no longer exists."));
			case EXPIRED -> this.player.sendSystemMessage(Text.red("That challenge expired."));
			case TARGET_BUSY -> this.player.sendSystemMessage(Text.red("You are already in a duel."));
			case ECONOMY_UNAVAILABLE -> this.player.sendSystemMessage(
					Text.red("EconomyCraft is unavailable. Try again later."));
			case INSUFFICIENT_FUNDS -> this.player.sendSystemMessage(
					Text.red("One of you cannot afford the money wager."));
			case MISSING_ITEMS -> this.player.sendSystemMessage(Text.red(
					"One of you no longer has the staked items. The duel was cancelled and refunded."));
			default -> this.player.sendSystemMessage(Text.red("The duel could not be started."));
		}
		refresh();
	}

	private String format(long amount) {
		return LuxSmpCore.economy == null || !LuxSmpCore.economy.available()
				? Text.formatNumber(amount) : LuxSmpCore.economy.format(amount);
	}
}
