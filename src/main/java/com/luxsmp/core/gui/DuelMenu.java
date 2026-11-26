package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.WeeklyConfig;
import com.luxsmp.core.duel.DuelManager;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;

/** Builds a duel challenge: money stake, item stake and the invitation. */
public final class DuelMenu extends LuxMenu {
	private static final int INFO = 4;
	private static final int TARGET = 13;
	private static final int DECREASE = 19;
	private static final int INCREASE = 20;
	private static final int INCREASE_BIG = 21;
	private static final int CLEAR = 22;
	private static final int ITEMS = 24;
	private static final int PREVIEW_START = 36;
	private static final int PREVIEW_SLOTS = 9;
	private static final int SEND = 49;
	private static final int BACK = 53;

	private final UUID targetId;
	private final String targetName;

	private DuelMenu(int syncId, ServerPlayer player, UUID targetId, String targetName) {
		super(syncId, player, 6);
		this.targetId = targetId;
		this.targetName = targetName;
		refresh();
	}

	public static void open(ServerPlayer player, ServerPlayer target) {
		open(player, target.getUUID(), target.getGameProfile().name());
	}

	public static void open(ServerPlayer player, UUID targetId, String targetName) {
		Menus.open(player, Component.literal("Duel " + targetName).withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new DuelMenu(syncId, p, targetId, targetName));
	}

	@Override
	protected void build() {
		DuelManager duels = LuxSmpCore.duels;
		DuelManager.WagerDraft draft = duels == null ? new DuelManager.WagerDraft()
				: duels.draft(this.player.getUUID());
		WeeklyConfig.Duels settings = duels == null ? null : duels.settings();
		long step = settings == null ? 1_000L : Math.max(1L, settings.moneyStep);
		long max = settings == null ? 0L : Math.max(0L, settings.maxMoneyWager);
		boolean active = LuxSmpCore.week != null && LuxSmpCore.week.pvpActive();

		label(INFO, "minecraft:iron_sword", Text.gold("Duel Challenge"),
				Text.gray("Weekly mode: ").copy().append(Text.white(LuxSmpCore.week == null
						? "none" : LuxSmpCore.week.mode().displayName())),
				Text.gray("Money wager: ").copy().append(Text.green(draft.money <= 0L
						? "none" : format(draft.money))),
				Text.gray("Item stacks wagered: ").copy().append(Text.white(String.valueOf(draft.items.size()))),
				active ? Text.yellow("Your opponent must match the money wager")
						: Text.red("Duels open during PvP Week"));

		ItemStack head = ItemStacks.head();
		named(head, Text.gold(this.targetName),
				List.of(Text.gray("Opponent"),
						Text.gray("They can decline at any time before accepting")));
		set(TARGET, head);

		label(DECREASE, "minecraft:redstone", Text.gold("-" + format(step)),
				Text.gray("Lower the money wager"));
		label(INCREASE, "minecraft:emerald", Text.gold("+" + format(step)),
				Text.gray("Raise the money wager"));
		label(INCREASE_BIG, "minecraft:emerald_block", Text.gold("+" + format(step * 10L)),
				Text.gray("Raise the money wager by ten steps"));
		label(CLEAR, "minecraft:barrier", Text.gold("Clear money"),
				Text.gray("Remove the money wager"));

		label(ITEMS, "minecraft:chest", Text.gold("Choose items"),
				Text.gray("Pick stacks from your inventory"),
				Text.gray("They are only reserved when the duel starts"),
				Text.yellow("Click to select"));

		for (int i = 0; i < Math.min(PREVIEW_SLOTS, draft.items.size()); i++) {
			ItemStack stack = draft.items.get(i).copy();
			named(stack, Text.gold(stack.getHoverName().getString()),
					List.of(Text.gray("Wagered stack"), Text.gray("x" + stack.getCount())));
			set(PREVIEW_START + i, stack);
		}

		ItemStack send = new ItemStack(active ? Items.DIAMOND_SWORD : Items.BARRIER);
		named(send, active ? Text.green("Send Challenge").withStyle(ChatFormatting.BOLD)
						: Text.red("PvP Week is not active"),
				List.of(Text.gray("Opponent: ").copy().append(Text.white(this.targetName)),
						Text.gray("Money: ").copy().append(Text.green(draft.money <= 0L
								? "none" : format(draft.money))),
						Text.gray("Maximum wager: ").copy().append(Text.white(format(max))),
						active ? Text.yellow("Click to send") : Text.gray("Ask an admin to start PvP Week")));
		set(SEND, send);

		label(BACK, "minecraft:arrow", Text.gold("Back"),
				Text.gray("Return to the player list"));
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		DuelManager duels = LuxSmpCore.duels;
		if (duels == null) {
			return;
		}
		DuelManager.WagerDraft draft = duels.draft(this.player.getUUID());
		WeeklyConfig.Duels settings = duels.settings();
		long step = settings == null ? 1_000L : Math.max(1L, settings.moneyStep);
		long max = settings == null ? 0L : Math.max(0L, settings.maxMoneyWager);
		switch (slot) {
			case DECREASE -> draft.money = Math.max(0L, draft.money - step);
			case INCREASE -> draft.money = Math.min(max, draft.money + step);
			case INCREASE_BIG -> draft.money = Math.min(max, draft.money + step * 10L);
			case CLEAR -> draft.money = 0L;
			case ITEMS -> DuelItemSelectMenu.open(this.player, "Wager items",
					() -> open(this.player, this.targetId, this.targetName));
			case SEND -> send(duels, draft);
			case BACK -> DuelPlayerListMenu.open(this.player);
			default -> {
			}
		}
		if (slot != ITEMS && slot != SEND && slot != BACK) {
			refresh();
		}
	}

	private void send(DuelManager duels, DuelManager.WagerDraft draft) {
		var server = this.player.level().getServer();
		if (server == null) {
			return;
		}
		ServerPlayer target = server.getPlayerList().getPlayer(this.targetId);
		if (target == null) {
			this.player.sendSystemMessage(Text.red(this.targetName + " is no longer online."));
			return;
		}
		DuelManager.ChallengeResult result = duels.challenge(this.player, target, draft.money,
				List.copyOf(draft.items));
		switch (result) {
			case SUCCESS -> {
				this.player.closeContainer();
				return;
			}
			case MODE_INACTIVE -> this.player.sendSystemMessage(
					Text.red("Duels only run during PvP Week."));
			case SELF_TARGET -> this.player.sendSystemMessage(Text.red("You cannot duel yourself."));
			case ALREADY_BUSY -> this.player.sendSystemMessage(
					Text.red("Finish or cancel your current duel first."));
			case TARGET_BUSY -> this.player.sendSystemMessage(
					Text.red(this.targetName + " is already in a duel or challenge."));
			case ECONOMY_UNAVAILABLE -> this.player.sendSystemMessage(
					Text.red("EconomyCraft is unavailable. Try a wager without money."));
			case INSUFFICIENT_FUNDS -> this.player.sendSystemMessage(
					Text.red("You cannot afford that wager."));
			default -> this.player.sendSystemMessage(Text.red(
					"You no longer have the items you wagered. Reselect them and try again."));
		}
		refresh();
	}

	private String format(long amount) {
		return LuxSmpCore.economy == null || !LuxSmpCore.economy.available()
				? Text.formatNumber(amount) : LuxSmpCore.economy.format(amount);
	}
}
