package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.market.MarketMenu;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Main LuxSMP hub. */
public final class MainMenu extends LuxMenu {
	private static final int INFO = 4;
	private static final int MACHINES = 19;
	private static final int MARKET = 20;
	private static final int BOOSTS = 21;
	private static final int SERVER_SHOP = 22;
	private static final int COSMETICS = 23;
	private static final int CRATES = 24;
	private static final int WEEKLY = 25;
	private static final int PLAYER_INFO = 40;

	private MainMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("LuxSMP Core").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new MainMenu(syncId, p));
	}

	@Override
	protected void build() {
		long balance = LuxSmpCore.economy == null ? 0L : LuxSmpCore.economy.balance(this.player.getUUID());
		label(INFO, "minecraft:nether_star", Text.gold("LuxSMP Core"),
				Text.gray("Server-side machines, markets and cosmetics"),
				Text.gray("Balance: ").copy().append(Text.green(LuxSmpCore.economy == null
						? "unavailable" : LuxSmpCore.economy.format(balance))),
				Text.gray("Weekly mode: ").copy().append(Text.white(LuxSmpCore.week == null
						? "none" : LuxSmpCore.week.mode().displayName())),
				Text.darkGray("Everything works with a vanilla client"));

		machinesButton();
		label(MARKET, "minecraft:emerald", Text.gold("Black Market"),
				Text.gray("Rotating offers with limited stock"),
				Text.gray("Boosts, tokens, crates and cosmetics"),
				Text.yellow("Click to browse"));
		label(BOOSTS, "minecraft:blaze_powder", Text.gold("Boosts"),
				Text.gray("Temporary mining, speed, night vision"),
				Text.gray("and XP multipliers"),
				Text.yellow("Click to manage"));
		label(SERVER_SHOP, "minecraft:gold_ingot", Text.gold("Server Shop"),
				Text.gray("Open EconomyCraft's /eco menu"),
				Text.gray("Buy and sell items with your balance"),
				Text.yellow("Click to open"));
		label(COSMETICS, "minecraft:name_tag", Text.gold("Cosmetics"),
				Text.gray("Particle auras, titles and effects"),
				Text.gray("Purely visual, no gameplay advantage"),
				Text.yellow("Click to open"));
		label(CRATES, "minecraft:chest", Text.gold("Loot Boxes"),
				Text.gray("Buy crate blocks and view reward odds"),
				Text.gray("Place a crate block and right-click to roll"),
				Text.yellow("Click to open"));
		label(PLAYER_INFO, "minecraft:book", Text.gold("Player Information"),
				Text.gray("Your machines, boosts, cosmetics"),
				Text.gray("and crate collection"));
		label(WEEKLY, "minecraft:clock", Text.gold("Weekly Mode"),
				Text.gray("Farming Week opens the markets"),
				Text.gray("PvP Week opens bounties and duels"),
				Text.yellow("Click to view"));
	}

	private void machinesButton() {
		int owned = LuxSmpCore.machines == null ? 0 : LuxSmpCore.machines.countOwned(this.player.getUUID());
		int limit = LuxSmpCore.config == null ? 0 : LuxSmpCore.config.machines.maxMachinesPerPlayer;
		label(MACHINES, "minecraft:barrel", Text.gold("Machines"),
				Text.gray("Buy, place and manage your machines"),
				Text.gray("Owned: ").copy().append(Text.white(owned + " / " + limit)),
				Text.yellow("Click to open"));
	}

	/** Opens EconomyCraft's shop for the player; only during Farming Week. */
	static void openServerShop(ServerPlayer player) {
		if (LuxSmpCore.week == null || !LuxSmpCore.week.farmingActive()) {
			player.sendSystemMessage(Text.red("The server shop is only open during Farming Week."));
			return;
		}
		var server = player.level().getServer();
		if (server == null) {
			return;
		}
		if (server.getCommands().getDispatcher().getRoot().getChild("eco") == null) {
			player.sendSystemMessage(Text.red("EconomyCraft's server shop is not available."));
			return;
		}
		try {
			player.closeContainer();
			server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "eco");
		} catch (RuntimeException exception) {
			LuxSmpCore.LOGGER.error("Could not open EconomyCraft's server shop", exception);
			player.sendSystemMessage(Text.red("The server shop could not be opened."));
		}
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		switch (slot) {
			case MACHINES -> MachineListMenu.open(this.player);
			case MARKET -> {
				if (LuxSmpCore.week == null || !LuxSmpCore.week.farmingActive()) {
					this.player.sendSystemMessage(
							Text.red("The Black Market is only open during Farming Week."));
					return;
				}
				MarketMenu.open(this.player);
			}
			case BOOSTS -> BoostsMenu.open(this.player);
			case SERVER_SHOP -> openServerShop(this.player);
			case COSMETICS -> CosmeticsMenu.open(this.player);
			case CRATES -> CratesMenu.open(this.player);
			case WEEKLY -> WeeklyMenu.open(this.player);
			case PLAYER_INFO, INFO -> PlayerInfoMenu.open(this.player);
			default -> {
			}
		}
	}
}
