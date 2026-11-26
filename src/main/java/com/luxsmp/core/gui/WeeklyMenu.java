package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.market.MarketMenu;
import com.luxsmp.core.util.Text;
import com.luxsmp.core.week.WeeklyMode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Shows the active weekly mode and every feature it opens. */
public final class WeeklyMenu extends LuxMenu {
	private static final int INFO = 4;
	private static final int MARKET = 19;
	private static final int MACHINES = 20;
	private static final int SERVER_SHOP = 21;
	private static final int BOUNTIES = 22;
	private static final int DUELS = 23;
	private static final int BACK = 49;

	private WeeklyMenu(int syncId, ServerPlayer player) {
		super(syncId, player, 6);
		refresh();
	}

	public static void open(ServerPlayer player) {
		Menus.open(player, Component.literal("Weekly Mode").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new WeeklyMenu(syncId, p));
	}

	@Override
	protected void build() {
		WeeklyMode mode = LuxSmpCore.week == null ? WeeklyMode.NONE : LuxSmpCore.week.mode();
		boolean farming = mode.farming();
		boolean pvp = mode.pvp();

		label(INFO, mode.icon(), Text.gold(mode.displayName()),
				Text.gray(mode.description()),
				Text.gray("Administrators switch modes with"),
				Text.gray("/lux admin week farming|pvp|stop"),
				Text.gray("Only one mode can be active at a time"));

		label(MARKET, "minecraft:emerald", farming ? Text.gold("Black Market") : Text.red("Black Market (locked)"),
				Text.gray("Rotating offers and limited stock"),
				farming ? Text.green("Open during Farming Week")
						: Text.gray("Requires Farming Week"));

		label(MACHINES, "minecraft:barrel", farming ? Text.gold("Machine Market") : Text.red("Machine Market (locked)"),
				Text.gray("Buy new machines; existing ones stay manageable"),
				farming ? Text.green("Open during Farming Week")
						: Text.gray("Requires Farming Week"));

		label(SERVER_SHOP, "minecraft:gold_ingot",
				farming ? Text.gold("Server Shop") : Text.red("Server Shop (locked)"),
				Text.gray("EconomyCraft's /eco shop"),
				farming ? Text.green("Open during Farming Week")
						: Text.gray("Requires Farming Week"));

		label(BOUNTIES, "minecraft:gold_ingot", pvp ? Text.gold("Bounties") : Text.red("Bounties (locked)"),
				Text.gray("Claim rewards from players you killed"),
				pvp ? Text.green("Open during PvP Week")
						: Text.gray("Requires PvP Week"));

		label(DUELS, "minecraft:iron_sword", pvp ? Text.gold("Player Duels") : Text.red("Duels (locked)"),
				Text.gray("Wager money and items against another player"),
				pvp ? Text.green("Open during PvP Week")
						: Text.gray("Requires PvP Week"));

		backButton(BACK);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		switch (slot) {
			case MARKET -> MarketMenu.open(this.player);
			case MACHINES -> MachineListMenu.open(this.player);
			case SERVER_SHOP -> MainMenu.openServerShop(this.player);
			case BOUNTIES -> BountyMenu.open(this.player);
			case DUELS -> DuelPlayerListMenu.open(this.player);
			case BACK -> MainMenu.open(this.player);
			default -> {
			}
		}
	}
}
