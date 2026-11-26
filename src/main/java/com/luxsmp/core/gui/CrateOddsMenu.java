package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LootBoxesConfig;
import com.luxsmp.core.reward.RewardService;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Shows every reward and its exact probability. */
public final class CrateOddsMenu extends LuxMenu {
	private static final int BACK = 49;
	private static final int MAIN = 53;

	private final String crateId;

	private CrateOddsMenu(int syncId, ServerPlayer player, String crateId) {
		super(syncId, player, 6);
		this.crateId = crateId;
		refresh();
	}

	public static void open(ServerPlayer player, String crateId) {
		Menus.open(player, Component.literal("Crate Odds").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new CrateOddsMenu(syncId, p, crateId));
	}

	@Override
	protected void build() {
		LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes == null
				? null : LuxSmpCore.lootBoxes.crate(this.crateId);
		if (crate == null) {
			label(22, "minecraft:barrier", Text.red("This crate is not configured"));
			backButton(BACK);
			return;
		}
		label(4, "minecraft:book", Text.gold(crate.displayName + " odds"),
				Text.gray("Exact probability for every reward"),
				crate.guaranteedAfterOpens > 0
						? Text.gray("Guaranteed reward every " + crate.guaranteedAfterOpens + " opens")
						: Text.gray("No guaranteed reward configured"));
		int slot = 9;
		for (LootBoxesConfig.CrateReward reward : crate.rewards) {
			if (slot >= 45 || reward == null) {
				break;
			}
			double chance = LuxSmpCore.lootBoxes.chance(this.crateId, reward);
			ItemStack icon = new ItemStack(net.minecraft.world.item.Items.PAPER);
			named(icon, Text.white(reward.displayName), List.of(
					Text.gray(RewardService.describe(reward.type, reward.value, reward.amount)),
					Text.gray("Chance: ").copy().append(Text.gold(Text.percent(chance))),
					reward.guaranteed ? Text.green("Guaranteed pool") : Text.darkGray("Normal pool")));
			set(slot++, icon);
		}
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK) {
			CratesMenu.open(this.player);
		} else if (slot == MAIN) {
			MainMenu.open(this.player);
		}
	}
}
