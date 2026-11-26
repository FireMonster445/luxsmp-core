package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.BoostsConfig;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Lists configured boosts with remaining time and purchase buttons. */
public final class BoostsMenu extends LuxMenu {
	private static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 17};
	private static final int BACK = 49;
	private static final int MAIN = 53;

	private BoostsMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("Boosts").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new BoostsMenu(syncId, p));
	}

	@Override
	protected void build() {
		label(4, "minecraft:blaze_powder", Text.gold("Boosts"),
				Text.gray("Temporary, persistent buffs"),
				Text.gray("They keep counting while you are offline"),
				Text.darkGray("XP boost multiplies experience from vanilla sources"));
		List<BoostsConfig.BoostConfig> boosts = LuxSmpCore.config == null
				? List.of() : LuxSmpCore.config.boosts.boosts;
		for (int i = 0; i < Math.min(SLOTS.length, boosts.size()); i++) {
			BoostsConfig.BoostConfig boost = boosts.get(i);
			if (boost == null) {
				continue;
			}
			long remaining = LuxSmpCore.boosts == null ? 0L
					: LuxSmpCore.boosts.remainingMillis(this.player.getUUID(), boost.id);
			ItemStack icon = ItemStacks.stack(boost.icon, 1);
			named(icon, Text.gold(boost.displayName), List.of(
					Text.gray("Duration: ").copy().append(Text.white(boost.durationMinutes + "m")),
					boost.xpMultiplier > 1.0
							? Text.gray("XP multiplier: ").copy().append(Text.white("x" + boost.xpMultiplier))
							: Text.gray("Effect: ").copy().append(Text.white(boost.effect)),
					remaining > 0L
							? Text.green("Active: " + Text.formatDuration(remaining) + " remaining")
							: Text.gray("Not active"),
					boost.purchasable
							? Text.gray("Price: ").copy().append(Text.green(LuxSmpCore.economy == null
									? String.valueOf(boost.price) : LuxSmpCore.economy.format(boost.price)))
							: Text.darkGray("Not purchasable"),
					boost.purchasable ? Text.yellow("Click to activate") : Text.darkGray("Obtained from rewards")));
			set(SLOTS[i], icon);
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
		List<BoostsConfig.BoostConfig> boosts = LuxSmpCore.config == null
				? List.of() : LuxSmpCore.config.boosts.boosts;
		for (int i = 0; i < SLOTS.length; i++) {
			if (SLOTS[i] == slot && i < boosts.size()) {
				BoostsConfig.BoostConfig boost = boosts.get(i);
				if (boost == null || !boost.purchasable) {
					return;
				}
				boolean success = LuxSmpCore.boosts.purchase(this.player, boost.id);
				if (!success) {
					return;
				}
				refresh();
				return;
			}
		}
	}
}
