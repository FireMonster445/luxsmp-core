package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LootBoxesConfig;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Crate block shop: counts, purchases and odds. Opening happens on the placed block. */
public final class CratesMenu extends LuxMenu {
	private static final int[] CRATE_SLOTS = {10, 12, 14};
	private static final int[] BUY_SLOTS = {19, 21, 23};
	private static final int[] ODDS_SLOTS = {28, 30, 32};
	private static final int BACK = 49;
	private static final int MAIN = 53;

	private List<String> crateIds = List.of();

	private CratesMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("Loot Boxes").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new CratesMenu(syncId, p));
	}

	@Override
	protected void build() {
		this.crateIds = LuxSmpCore.lootBoxes == null ? List.of() : LuxSmpCore.lootBoxes.crateIds();
		for (int i = 0; i < Math.min(CRATE_SLOTS.length, this.crateIds.size()); i++) {
			String id = this.crateIds.get(i);
			LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes.crate(id);
			Item item = ModRegistry.crateItem(id);
			if (crate == null || item == null) {
				continue;
			}
			int count = LuxSmpCore.lootBoxes.countCrateItems(this.player, id);
			ItemStack icon = new ItemStack(item, Math.max(1, Math.min(64, count)));
			named(icon, Text.gold(crate.displayName), List.of(
					Text.gray("Crate blocks: ").copy().append(Text.white(String.valueOf(count))),
					Text.gray("Rewards: ").copy().append(Text.white(String.valueOf(crate.rewards.size()))),
					count > 0 ? Text.yellow("Place one and right-click it to roll")
							: Text.gray("Buy one below, then place it"),
					Text.darkGray("The center reward after the spin wins")));
			set(CRATE_SLOTS[i], icon);

			ItemStack buy = new ItemStack(net.minecraft.world.item.Items.EMERALD);
			named(buy, Text.green("Buy " + crate.displayName), List.of(
					Text.gray("Price: ").copy().append(Text.green(LuxSmpCore.economy == null
							? String.valueOf(crate.price) : LuxSmpCore.economy.format(crate.price))),
					Text.gray("You receive a placeable crate block"),
					Text.yellow("Click to purchase")));
			set(BUY_SLOTS[i], buy);

			ItemStack odds = new ItemStack(net.minecraft.world.item.Items.BOOK);
			named(odds, Text.aqua("View odds"), List.of(
					Text.gray("See every possible reward"),
					Text.gray("and its exact probability"),
					Text.yellow("Click to view")));
			set(ODDS_SLOTS[i], odds);
		}
		label(4, "minecraft:chest", Text.gold("Crate Blocks"),
				Text.gray("Buy a crate block and place it"),
				Text.gray("Right-click the block, then press Roll"),
				Text.darkGray("The reward in the middle of the spin is yours"));
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK || slot == MAIN) {
			MainMenu.open(this.player);
			return;
		}
		for (int i = 0; i < this.crateIds.size(); i++) {
			if (i >= CRATE_SLOTS.length) {
				break;
			}
			String id = this.crateIds.get(i);
			LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes.crate(id);
			if (CRATE_SLOTS[i] == slot && crate != null) {
				this.player.sendSystemMessage(Text.green("Place a " + crate.displayName
						+ " block and right-click it to roll."));
				return;
			}
			if (BUY_SLOTS[i] == slot) {
				LuxSmpCore.lootBoxes.buy(this.player, id);
				refresh();
				return;
			}
			if (ODDS_SLOTS[i] == slot) {
				CrateOddsMenu.open(this.player, id);
				return;
			}
		}
	}
}
