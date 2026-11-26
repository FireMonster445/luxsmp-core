package com.luxsmp.core.market;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.gui.LuxMenu;
import com.luxsmp.core.gui.MainMenu;
import com.luxsmp.core.gui.Menus;
import com.luxsmp.core.reward.RewardService;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Eight rotating offers with prices, rarity and stock. */
public final class MarketMenu extends LuxMenu {
	private static final int[] OFFER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 22};
	private static final int BACK = 49;
	private static final int MAIN = 53;

	private List<BlackMarketManager.OfferState> offers = List.of();

	private MarketMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		if (LuxSmpCore.week == null || !LuxSmpCore.week.farmingActive()) {
			player.sendSystemMessage(Text.red("The Black Market is only open during Farming Week."));
			return;
		}
		Menus.open(player, Component.literal("Black Market").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new MarketMenu(syncId, p));
	}

	@Override
	protected void build() {
		this.offers = LuxSmpCore.market == null ? List.of() : LuxSmpCore.market.offers();
		label(4, "minecraft:emerald", Text.gold("Black Market"),
				Text.gray("Rotates every " + (LuxSmpCore.config == null ? 0
						: LuxSmpCore.config.market.rotationHours) + " hours"),
				Text.gray("Next rotation in ").copy().append(Text.white(
						Text.formatDuration(LuxSmpCore.market == null ? 0L : LuxSmpCore.market.millisUntilRotation()))),
				Text.darkGray("Stock is persistent and shared by the whole server"));

		for (int i = 0; i < Math.min(this.offers.size(), OFFER_SLOTS.length); i++) {
			BlackMarketManager.OfferState state = this.offers.get(i);
			ItemStack icon = ItemStacks.stack(state.config().icon, 1);
			String stock = state.unlimited() ? "Unlimited" : state.stock() + " in stock";
			stock = state.unlimited() || state.stock() > 0 ? stock : "Sold out";
			named(icon, Text.legacy(rarityColor(state.config().rarity) + state.config().displayName),
					List.of(
							Text.gray("Price: ").copy().append(Text.green(LuxSmpCore.economy == null
									? String.valueOf(state.config().price)
									: LuxSmpCore.economy.format(state.config().price))),
							Text.gray("Reward: ").copy().append(Text.white(RewardService.describe(
									state.config().reward.type, state.config().reward.id, state.config().reward.amount))),
							Text.gray(stock),
							state.unlimited() || state.stock() > 0
									? Text.yellow("Click to purchase")
									: Text.red("Restocks next rotation")));
			set(OFFER_SLOTS[i], icon);
		}
		if (this.offers.isEmpty()) {
			label(22, "minecraft:barrier", Text.red("No offers are configured"));
		}
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK || slot == MAIN) {
			MainMenu.open(this.player);
			return;
		}
		for (int i = 0; i < OFFER_SLOTS.length; i++) {
			if (OFFER_SLOTS[i] == slot && i < this.offers.size()) {
				buy(this.offers.get(i));
				return;
			}
		}
	}

	private void buy(BlackMarketManager.OfferState state) {
		BlackMarketManager.Result result = LuxSmpCore.market.purchase(this.player, state.config().id);
		switch (result) {
			case SUCCESS -> this.player.sendSystemMessage(Text.green("Purchased " + state.config().displayName + "."));
			case OUT_OF_STOCK -> this.player.sendSystemMessage(Text.red("That offer is sold out."));
			case INSUFFICIENT_FUNDS -> this.player.sendSystemMessage(Text.red("You cannot afford that offer ("
					+ (LuxSmpCore.economy == null ? state.config().price
					: LuxSmpCore.economy.format(state.config().price)) + ")."));
			case UNAVAILABLE -> this.player.sendSystemMessage(Text.red("The economy is unavailable right now."));
			case NOT_FOUND -> this.player.sendSystemMessage(Text.red("That offer is no longer available."));
			case MODE_LOCKED -> this.player.sendSystemMessage(
					Text.red("The Black Market is only open during Farming Week."));
			default -> this.player.sendSystemMessage(Text.red("The purchase failed and your money was refunded."));
		}
		refresh();
	}

	private static String rarityColor(String rarity) {
		return switch (rarity == null ? "COMMON" : rarity.toUpperCase(java.util.Locale.ROOT)) {
			case "RARE" -> "&b";
			case "LEGENDARY" -> "&6";
			case "EPIC" -> "&5";
			default -> "&f";
		};
	}
}
