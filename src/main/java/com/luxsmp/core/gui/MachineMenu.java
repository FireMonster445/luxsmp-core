package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.MachinesConfig;
import com.luxsmp.core.machine.Machine;
import com.luxsmp.core.polymer.MachineBlock;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Management screen for a single machine. */
public final class MachineMenu extends LuxMenu {
	private static final int ICON = 4;
	private static final int STATUS = 10;
	private static final int STORED = 12;
	private static final int RATE = 14;
	private static final int LEVEL = 16;
	private static final int COLLECT = 20;
	private static final int UPGRADE = 22;
	private static final int INFO = 24;
	private static final int REMOVE = 26;
	private static final int STORAGE_START = 27;
	private static final int STORAGE_END = 52;
	private static final int BACK = 53;

	private final String machineId;

	private MachineMenu(int syncId, ServerPlayer player, String machineId) {
		super(syncId, player, 6);
		this.machineId = machineId;
		refresh();
	}

	public static void open(ServerPlayer player, String machineId) {
		Menus.open(player, Component.literal("Machine").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new MachineMenu(syncId, p, machineId));
	}

	@Override
	protected void build() {
		Optional<Machine> optional = LuxSmpCore.machines == null
				? Optional.empty() : LuxSmpCore.machines.byId(this.machineId);
		if (optional.isEmpty()) {
			label(22, "minecraft:barrier", Text.red("This machine no longer exists"));
			backButton(BACK);
			return;
		}
		Machine machine = optional.get();
		if (!machine.canManage(this.player.getUUID())) {
			label(22, "minecraft:barrier", Text.red("You do not have access to this machine"),
					Text.gray("Only the owner and trusted players may use it"));
			backButton(BACK);
			return;
		}
		MachinesConfig.MachineTypeConfig config = LuxSmpCore.machines.typeConfig(machine.type());
		String name = config == null ? machine.type().displayName() : config.displayName;
		int capacity = LuxSmpCore.machines.capacity(machine);
		int stored = machine.totalStored();
		double rate = LuxSmpCore.machines.ratePerMinute(machine);

		ItemStack icon = new ItemStack(ModRegistry.machineItem(machine.type()));
		named(icon, Text.gold(name),
				List.of(Text.gray("Level " + roman(machine.level()) + " of "
								+ roman(LuxSmpCore.machines.maxLevel(machine.type()))),
						Text.gray(machine.dimensionId() + " @ " + machine.pos().toShortString())));
		set(ICON, icon);

		label(STATUS, machine.active() ? "minecraft:lime_dye" : "minecraft:red_dye",
				machine.active() ? Text.green("Production active") : Text.red("Production inactive"),
				Text.gray("Machines produce using timestamps"),
				Text.gray("No chunk loading is required"));

		label(STORED, "minecraft:chest", Text.gold("Storage"),
				Text.gray("Stored: ").copy().append(Text.white(stored + " / " + capacity)),
				Text.gray("Storage fills up while you are away"));

		label(RATE, "minecraft:clock", Text.gold("Production"),
				Text.gray(String.format("%.1f items per minute", rate)),
				Text.gray("Offline production limit: "
						+ (LuxSmpCore.config == null ? 0 : LuxSmpCore.config.machines.maxOfflineProductionHours) + "h"));

		label(LEVEL, "minecraft:experience_bottle", Text.gold("Level " + roman(machine.level())),
				Text.gray("Capacity: ").copy().append(Text.white(String.valueOf(capacity))),
				Text.gray("Rate: ").copy().append(Text.white(String.format("%.1f/min", rate))));

		label(COLLECT, "minecraft:hopper", Text.gold("Collect resources"),
				Text.gray("Moves everything into your inventory"),
				Text.gray("Overflow is queued safely"));
		long upgradeCost = LuxSmpCore.machines.upgradeCost(machine);
		if (upgradeCost < 0L) {
			label(UPGRADE, "minecraft:barrier", Text.gray("Upgrade machine"),
					Text.gray("Already at the maximum level"));
		} else {
			label(UPGRADE, "minecraft:nether_star", Text.gold("Upgrade machine"),
					Text.gray("Cost: ").copy().append(Text.green(LuxSmpCore.economy == null
							? String.valueOf(upgradeCost) : LuxSmpCore.economy.format(upgradeCost))),
					Text.gray("Level " + roman(machine.level() + 1) + " increases rate and storage"),
					Text.yellow("Click to upgrade"));
		}

		label(INFO, "minecraft:book", Text.gold("Machine information"),
				Text.gray("Owner: ").copy().append(Text.white(ownerName(machine))),
				Text.gray("Created: ").copy().append(Text.white(Text.formatDuration(
						System.currentTimeMillis() - machine.createdAt()) + " ago")),
				Text.gray("Trusted players: ").copy().append(Text.white(String.valueOf(machine.trusted().size()))),
				Text.darkGray("Click to print details to chat"));

		label(REMOVE, "minecraft:tnt", Text.red("Remove machine"),
				Text.gray("Returns the machine and its contents"),
				Text.gray("Requires confirmation"));

		int slot = STORAGE_START;
		int shown = 0;
		for (Map.Entry<String, Integer> entry : machine.storage().entrySet()) {
			if (slot > STORAGE_END) {
				break;
			}
			ItemStack stack = ItemStacks.stack(entry.getKey(), Math.min(64, entry.getValue()));
			if (stack.isEmpty()) {
				continue;
			}
			named(stack, Text.white(displayName(entry.getKey())),
					List.of(Text.gray("Stored: ").copy().append(Text.white(String.valueOf(entry.getValue())))));
			set(slot++, stack);
			shown++;
		}
		if (shown == 0) {
			label(STORAGE_START, "minecraft:light_gray_stained_glass_pane", Text.gray("Storage is empty"),
					Text.gray("Resources appear here as they are produced"));
		}
		backButton(BACK);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		Optional<Machine> optional = LuxSmpCore.machines == null
				? Optional.empty() : LuxSmpCore.machines.byId(this.machineId);
		if (optional.isEmpty()) {
			MachineListMenu.open(this.player);
			return;
		}
		Machine machine = optional.get();
		if (!machine.canManage(this.player.getUUID())) {
			this.player.sendSystemMessage(Text.red("You do not have access to that machine."));
			MachineListMenu.open(this.player);
			return;
		}
		switch (slot) {
			case COLLECT -> collect(machine);
			case UPGRADE -> upgrade(machine);
			case INFO -> printInfo(machine);
			case REMOVE -> confirmRemoval(machine);
			case BACK -> MachineListMenu.open(this.player);
			default -> {
			}
		}
	}

	private void collect(Machine machine) {
		if (machine.totalStored() <= 0) {
			this.player.sendSystemMessage(Text.gray("This machine has nothing to collect yet."));
			return;
		}
		int moved = LuxSmpCore.machines.collect(machine, this.player);
		this.player.sendSystemMessage(Text.green("Collected " + moved + " items."));
		refresh();
	}

	private void upgrade(Machine machine) {
		if (LuxSmpCore.economy == null) {
			return;
		}
		long cost = LuxSmpCore.machines.upgradeCost(machine);
		if (cost < 0L) {
			this.player.sendSystemMessage(Text.gray("This machine is already at the maximum level."));
			return;
		}
		if (!LuxSmpCore.economy.available()) {
			this.player.sendSystemMessage(Text.red("The economy is unavailable right now."));
			return;
		}
		if (!LuxSmpCore.economy.charge(this.player.getUUID(), cost, "machine_upgrade")) {
			this.player.sendSystemMessage(Text.red("You cannot afford that upgrade ("
					+ LuxSmpCore.economy.format(cost) + ")."));
			return;
		}
		machine.setLevel(machine.level() + 1);
		LuxSmpCore.machines.persist();
		this.player.sendSystemMessage(Text.green("Machine upgraded to level " + roman(machine.level()) + "."));
		refresh();
	}

	private void printInfo(Machine machine) {
		MachinesConfig.MachineTypeConfig config = LuxSmpCore.machines.typeConfig(machine.type());
		String name = config == null ? machine.type().displayName() : config.displayName;
		this.player.sendSystemMessage(Text.gold("--- " + name + " ---"));
		this.player.sendSystemMessage(Text.gray("ID: ").copy().append(Text.white(machine.id())));
		this.player.sendSystemMessage(Text.gray("Owner: ").copy().append(Text.white(ownerName(machine))));
		this.player.sendSystemMessage(Text.gray("Location: ").copy().append(Text.white(
				machine.dimensionId() + " " + machine.pos().toShortString())));
		this.player.sendSystemMessage(Text.gray("Level: ").copy().append(Text.white(roman(machine.level()))));
		this.player.sendSystemMessage(Text.gray("Stored: ").copy().append(Text.white(
				machine.totalStored() + " / " + LuxSmpCore.machines.capacity(machine))));
		this.player.sendSystemMessage(Text.gray("Last production: ").copy().append(Text.white(
				Text.formatDuration(Math.max(0L, System.currentTimeMillis() - machine.lastProducedAt())) + " ago")));
	}

	private void confirmRemoval(Machine machine) {
		ConfirmMenu.open(this.player,
				Text.red("Remove this machine?"),
				List.of(Text.gray("The machine item and all stored resources"),
						Text.gray("will be returned to you."),
						Text.red("This cannot be undone.")),
				() -> remove(machine),
				() -> open(this.player, machine.id()));
	}

	private void remove(Machine machine) {
		LuxSmpCore.machines.grantContentsToOwner(machine, machine.owner(), this.player);
		Delivery.give(this.player, new ItemStack(ModRegistry.machineItem(machine.type())), "machine_removed");
		ServerLevel level = this.player.level().getServer() == null ? null
				: this.player.level().getServer().getLevel(machine.dimension());
		if (level != null && level.isLoaded(machine.pos())) {
			BlockState state = level.getBlockState(machine.pos());
			if (state.getBlock() instanceof MachineBlock) {
				level.removeBlock(machine.pos(), false);
			}
		}
		LuxSmpCore.machines.remove(machine);
		this.player.sendSystemMessage(Text.green("Machine removed and returned to your inventory."));
		MachineListMenu.open(this.player);
	}

	private String ownerName(Machine machine) {
		var online = this.player.level().getServer() == null ? null
				: this.player.level().getServer().getPlayerList().getPlayer(machine.owner());
		if (online != null) {
			return online.getGameProfile().name();
		}
		return machine.owner().toString();
	}

	private static String displayName(String itemId) {
		ItemStack stack = ItemStacks.stack(itemId, 1);
		return stack.isEmpty() ? itemId : stack.getHoverName().getString();
	}

	private static String roman(int value) {
		return switch (value) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> String.valueOf(value);
		};
	}
}
