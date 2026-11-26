package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Shows a player's LuxSMP progress. */
public final class PlayerInfoMenu extends LuxMenu {
	private static final int BACK = 49;

	private PlayerInfoMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("Player Information").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new PlayerInfoMenu(syncId, p));
	}

	@Override
	protected void build() {
		PlayerData data = LuxSmpCore.data.player(this.player.getUUID().toString(),
				this.player.getGameProfile().name());
		long balance = LuxSmpCore.economy == null ? 0L : LuxSmpCore.economy.balance(this.player.getUUID());

		ItemStack head = new ItemStack(Items.PLAYER_HEAD);
		named(head, Text.gold(this.player.getGameProfile().name()),
				List.of(Text.gray("LuxSMP member"),
						Text.gray("Balance: ").copy().append(Text.green(LuxSmpCore.economy == null
								? "unavailable" : LuxSmpCore.economy.format(balance)))));
		set(4, head);

		int machineCount = LuxSmpCore.machines == null ? 0 : LuxSmpCore.machines.countOwned(this.player.getUUID());
		int limit = LuxSmpCore.config == null ? 0 : LuxSmpCore.config.machines.maxMachinesPerPlayer;
		label(19, "minecraft:barrel", Text.gold("Machines"),
				Text.gray("Owned: ").copy().append(Text.white(machineCount + " / " + limit)),
				Text.gray("Manage them from the Machines menu"));

		StringBuilder crates = new StringBuilder();
		for (String id : new String[]{"COMMON", "RARE", "LEGENDARY"}) {
			if (!crates.isEmpty()) {
				crates.append(Text.legacyToSection("&7, "));
			}
			int count = LuxSmpCore.lootBoxes == null ? 0 : LuxSmpCore.lootBoxes.countCrateItems(this.player, id);
			crates.append(Text.legacyToSection("&f")).append(id).append(" ")
					.append(Text.legacyToSection("&7x")).append(count);
		}
		label(21, "minecraft:chest", Text.gold("Crate Blocks"),
				Text.gray("In inventory: ").copy().append(Component.literal(crates.toString())),
				Text.gray("Place one and right-click it to roll"));

		int base = 23;
		List<PlayerData.CrateRecord> history = data.crateHistory;
		for (int i = 0; i < Math.min(3, history.size()); i++) {
			PlayerData.CrateRecord record = history.get(i);
			label(23 + i, "minecraft:paper", Text.gold("Recent reward"),
					Text.gray(record.crate + ": ").copy().append(Text.white(record.reward)));
		}

		label(31, "minecraft:blaze_powder", Text.gold("Boosts"),
				Text.gray("Active: ").copy().append(Text.white(String.valueOf(
						LuxSmpCore.boosts == null ? 0 : LuxSmpCore.boosts.activeBoostCount(this.player.getUUID())))),
				Text.gray("Manage them from the Boosts menu"));

		label(33, "minecraft:name_tag", Text.gold("Cosmetics"),
				Text.gray("Owned: ").copy().append(Text.white(String.valueOf(data.cosmetics.size()))),
				Text.gray("Equipped: ").copy().append(Text.white(data.equipped.isEmpty() ? "none"
						: String.join(", ", data.equipped.values()))));

		if (data.home != null) {
			label(35, "minecraft:red_bed", Text.gold("Home"),
					Text.gray(data.home.dimension),
					Text.gray(String.format("%.0f, %.0f, %.0f", data.home.x, data.home.y, data.home.z)));
		} else {
			label(35, "minecraft:red_bed", Text.gold("Home"),
					Text.gray("No home set"),
					Text.gray("Use /lux sethome"));
		}

		backButton(BACK);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK) {
			MainMenu.open(this.player);
		}
	}
}
