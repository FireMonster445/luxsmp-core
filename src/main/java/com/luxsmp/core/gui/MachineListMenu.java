package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.MachinesConfig;
import com.luxsmp.core.machine.Machine;
import com.luxsmp.core.machine.MachineType;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Lists the four machine types for purchase and all machines owned by the player. */
public final class MachineListMenu extends LuxMenu {
	private static final int BACK = 49;
	private static final int MAIN = 53;
	private static final int PREV = 48;
	private static final int NEXT = 50;
	private static final int PAGE_SIZE = 36;

	private int page;

	private MachineListMenu(int syncId, ServerPlayer player, int page) {
		super(syncId, player, 6);
		this.page = Math.max(0, page);
		refresh();
	}

	public static void open(ServerPlayer player) {
		open(player, 0);
	}

	public static void open(ServerPlayer player, int page) {
		Menus.open(player, Component.literal("Machines").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new MachineListMenu(syncId, p, page));
	}

	@Override
	protected void build() {
		MachineType[] types = MachineType.values();
		for (int i = 0; i < types.length; i++) {
			configuredButton(i, types[i]);
		}
		label(4, "minecraft:barrel", Text.gold("Your Machines"),
				Text.gray("Buy a machine below, then place it"),
				Text.gray("Shift-click a purchase to buy instantly"));

		List<Machine> owned = LuxSmpCore.machines == null
				? List.of() : LuxSmpCore.machines.ownedBy(this.player.getUUID());
		int maxPage = Math.max(0, (owned.size() - 1) / PAGE_SIZE);
		this.page = Math.min(this.page, maxPage);
		int start = this.page * PAGE_SIZE;
		List<Machine> visible = new ArrayList<>();
		for (int i = start; i < Math.min(owned.size(), start + PAGE_SIZE); i++) {
			visible.add(owned.get(i));
		}
		int slot = 9;
		for (Machine machine : visible) {
			ItemStack icon = new ItemStack(ModRegistry.machineItem(machine.type()));
			MachinesConfig.MachineTypeConfig typeConfig = LuxSmpCore.machines.typeConfig(machine.type());
			String name = typeConfig == null ? machine.type().displayName() : typeConfig.displayName;
			int capacity = LuxSmpCore.machines.capacity(machine);
			named(icon, Text.gold(name + " (Level " + machine.level() + ")"),
					List.of(
							Text.gray("Stored: ").copy().append(Text.white(machine.totalStored() + " / " + capacity)),
							Text.gray("Rate: ").copy().append(Text.white(String.format("%.1f/min",
									LuxSmpCore.machines.ratePerMinute(machine)))),
							Text.gray(machine.dimensionId() + " @ " + machine.pos().toShortString()),
							machine.active() ? Text.green("Active") : Text.red("Inactive"),
							Text.yellow("Click to manage")));
			set(slot++, icon);
		}
		label(22, "minecraft:paper", Text.gold("Machine Storage"),
				Text.gray("Machines produce with timestamps"),
				Text.gray("They keep producing while offline"),
				Text.gray("up to the configured limit."));

		if (this.page > 0) {
			label(PREV, "minecraft:spectral_arrow", Text.gold("Previous page"));
		}
		if (this.page < maxPage) {
			label(NEXT, "minecraft:arrow", Text.gold("Next page"));
		}
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	private void configuredButton(int slot, MachineType type) {
		if (LuxSmpCore.config == null) {
			return;
		}
		MachinesConfig.MachineTypeConfig typeConfig = LuxSmpCore.machines.typeConfig(type);
		if (typeConfig == null) {
			label(slot, "minecraft:barrier", Text.red(type.displayName() + " (disabled)"),
					Text.gray("This machine is not configured"));
			return;
		}
		int owned = LuxSmpCore.machines.countOwned(this.player.getUUID());
		int limit = LuxSmpCore.config.machines.maxMachinesPerPlayer;
		MachinesConfig.LevelConfig first = typeConfig.level(1);
		boolean open = LuxSmpCore.week != null && LuxSmpCore.week.farmingActive();
		ItemStack icon = new ItemStack(ModRegistry.machineItem(type));
		named(icon, Text.gold(typeConfig.displayName),
				List.of(
						Text.gray("Price: ").copy().append(Text.green(LuxSmpCore.economy == null
								? String.valueOf(typeConfig.purchasePrice)
								: LuxSmpCore.economy.format(typeConfig.purchasePrice))),
						Text.gray("Starts at Level I"),
						Text.gray(String.format("%.1f items/minute, %d storage", first.ratePerMinute, first.storage)),
						Text.gray("Owned: ").copy().append(Text.white(owned + " / " + limit)),
						open ? Text.yellow("Click to purchase")
								: Text.red("Machine purchases need Farming Week")));
		set(slot, icon);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK) {
			MainMenu.open(this.player);
			return;
		}
		if (slot == MAIN) {
			MainMenu.open(this.player);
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
		MachineType[] types = MachineType.values();
		if (slot >= 0 && slot < types.length) {
			MachineType type = types[slot];
			if (LuxSmpCore.week == null || !LuxSmpCore.week.farmingActive()) {
				this.player.sendSystemMessage(
						Text.red("Machine purchases are only available during Farming Week."));
				return;
			}
			if (shift) {
				buy(type);
			} else {
				openPurchaseConfirmation(type);
			}
			return;
		}
		List<Machine> owned = LuxSmpCore.machines == null
				? List.of() : LuxSmpCore.machines.ownedBy(this.player.getUUID());
		int index = this.page * PAGE_SIZE + (slot - 9);
		if (slot >= 9 && slot < 9 + PAGE_SIZE && index >= 0 && index < owned.size()) {
			MachineMenu.open(this.player, owned.get(index).id());
		}
	}

	private void openPurchaseConfirmation(MachineType type) {
		MachinesConfig.MachineTypeConfig typeConfig = LuxSmpCore.machines.typeConfig(type);
		if (typeConfig == null) {
			return;
		}
		String price = LuxSmpCore.economy == null ? String.valueOf(typeConfig.purchasePrice)
				: LuxSmpCore.economy.format(typeConfig.purchasePrice);
		ConfirmMenu.open(this.player,
				Text.gold("Buy " + typeConfig.displayName + "?"),
				List.of(Text.gray("Cost: ").copy().append(Text.green(price)),
						Text.gray("You will receive a machine item."),
						Text.gray("Place it on the ground to activate it.")),
				() -> buy(type),
				() -> open(this.player));
	}

	private void buy(MachineType type) {
		if (LuxSmpCore.machines == null || LuxSmpCore.economy == null || LuxSmpCore.config == null) {
			return;
		}
		if (LuxSmpCore.week == null || !LuxSmpCore.week.farmingActive()) {
			this.player.sendSystemMessage(
					Text.red("Machine purchases are only available during Farming Week."));
			return;
		}
		MachinesConfig.MachineTypeConfig typeConfig = LuxSmpCore.machines.typeConfig(type);
		if (typeConfig == null) {
			this.player.sendSystemMessage(Text.red("That machine is not configured."));
			return;
		}
		if (LuxSmpCore.machines.countOwned(this.player.getUUID()) >= LuxSmpCore.config.machines.maxMachinesPerPlayer) {
			this.player.sendSystemMessage(Text.red("You have reached your machine limit."));
			return;
		}
		if (!LuxSmpCore.economy.available()) {
			this.player.sendSystemMessage(Text.red("The economy is unavailable right now. Purchase cancelled."));
			return;
		}
		if (!LuxSmpCore.economy.charge(this.player.getUUID(), typeConfig.purchasePrice, "machine_purchase")) {
			this.player.sendSystemMessage(Text.red("You cannot afford that machine ("
					+ LuxSmpCore.economy.format(typeConfig.purchasePrice) + ")."));
			return;
		}
		ItemStack stack = new ItemStack(ModRegistry.machineItem(type));
		boolean delivered = Delivery.give(this.player, stack, "machine_purchase");
		this.player.sendSystemMessage(Text.green("Purchased " + typeConfig.displayName + " for "
				+ LuxSmpCore.economy.format(typeConfig.purchasePrice) + ".")
				.copy().append(delivered ? Text.gray(" Place it on the ground to activate it.")
						: Text.yellow(" It was queued and will be delivered when you have space.")));
		refresh();
	}
}
