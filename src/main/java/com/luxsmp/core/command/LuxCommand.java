package com.luxsmp.core.command;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.CosmeticsConfig.CosmeticConfig;
import com.luxsmp.core.config.LootBoxesConfig;
import com.luxsmp.core.machine.Machine;
import com.luxsmp.core.machine.MachineType;
import com.luxsmp.core.polymer.MachineBlock;
import com.luxsmp.core.week.WeeklyMode;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.Targeting;
import com.luxsmp.core.util.Text;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;

/** /lux and /lux admin command tree. */
public final class LuxCommand {
	private LuxCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("lux")
				.executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					com.luxsmp.core.gui.MainMenu.open(player);
					return 1;
				});

		root.then(Commands.literal("machines").executes(context -> {
			open(context, "machines");
			return 1;
		}));
		root.then(Commands.literal("market").executes(context -> {
			open(context, "market");
			return 1;
		}));
		root.then(Commands.literal("cosmetics").executes(context -> {
			open(context, "cosmetics");
			return 1;
		}));
		root.then(Commands.literal("crates").executes(context -> {
			open(context, "crates");
			return 1;
		}));
		root.then(Commands.literal("boosts").executes(context -> {
			open(context, "boosts");
			return 1;
		}));
		root.then(Commands.literal("info").executes(context -> {
			open(context, "info");
			return 1;
		}));
		root.then(Commands.literal("sethome").executes(LuxCommand::setHome));
		root.then(Commands.literal("bounty").executes(context -> {
			com.luxsmp.core.gui.BountyMenu.open(context.getSource().getPlayerOrException());
			return 1;
		}));
		root.then(duelTree());
		root.then(Commands.literal("trust")
				.then(Commands.argument("player", EntityArgument.player())
						.executes(context -> setTrust(context, true))));
		root.then(Commands.literal("untrust")
				.then(Commands.argument("player", EntityArgument.player())
						.executes(context -> setTrust(context, false))));
		root.then(adminTree());
		dispatcher.register(root);
	}

	private static void open(CommandContext<CommandSourceStack> context, String screen)
			throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		switch (screen) {
			case "machines" -> com.luxsmp.core.gui.MachineListMenu.open(player);
			case "market" -> com.luxsmp.core.market.MarketMenu.open(player);
			case "cosmetics" -> com.luxsmp.core.gui.CosmeticsMenu.open(player);
			case "crates" -> com.luxsmp.core.gui.CratesMenu.open(player);
			case "boosts" -> com.luxsmp.core.gui.BoostsMenu.open(player);
			case "info" -> com.luxsmp.core.gui.PlayerInfoMenu.open(player);
			default -> com.luxsmp.core.gui.MainMenu.open(player);
		}
	}

	private static LiteralArgumentBuilder<CommandSourceStack> adminTree() {
		LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
				.executes(context -> {
					denyAdmin(context.getSource());
					return 0;
				});

		admin.then(weekTree());

		admin.then(Commands.literal("reload").executes(context -> {
			if (!requireAdmin(context.getSource())) {
				return 0;
			}
			List<String> problems = LuxSmpCore.reloadConfiguration();
			if (problems.isEmpty()) {
				context.getSource().sendSuccess(() -> Text.green("LuxSMP configuration reloaded."), true);
			} else {
				context.getSource().sendSuccess(() -> Text.yellow(
						"Reloaded with " + problems.size() + " problem(s):"), false);
				for (String problem : problems) {
					context.getSource().sendSuccess(() -> Text.gray(" - " + problem), false);
				}
			}
			return 1;
		}));

		admin.then(Commands.literal("give-machine")
				.then(Commands.argument("player", EntityArgument.player())
						.then(Commands.argument("machine", StringArgumentType.word())
								.executes(context -> giveMachine(context, 1))
								.then(Commands.argument("amount", IntegerArgumentType.integer(1, 64))
										.executes(context -> giveMachine(context,
												IntegerArgumentType.getInteger(context, "amount")))))));

		admin.then(Commands.literal("give-crate")
				.then(Commands.argument("player", EntityArgument.player())
						.then(Commands.argument("crate", StringArgumentType.word())
								.executes(context -> giveCrate(context, 1))
								.then(Commands.argument("amount", IntegerArgumentType.integer(1, 64))
										.executes(context -> giveCrate(context,
												IntegerArgumentType.getInteger(context, "amount")))))));

		admin.then(Commands.literal("give-cosmetic")
				.then(Commands.argument("player", EntityArgument.player())
						.then(Commands.argument("cosmetic", StringArgumentType.word())
								.executes(LuxCommand::giveCosmetic))));

		admin.then(Commands.literal("machine-info").executes(context -> {
			if (!requireAdmin(context.getSource())) {
				return 0;
			}
			ServerPlayer player = context.getSource().getPlayerOrException();
			Optional<Machine> machine = Targeting.machine(player, 10.0);
			if (machine.isEmpty()) {
				context.getSource().sendFailure(Text.red("Look at a machine within 10 blocks."));
				return 0;
			}
			printMachine(context.getSource(), machine.get());
			return 1;
		}));

		admin.then(Commands.literal("remove-machine").executes(context -> {
			if (!requireAdmin(context.getSource())) {
				return 0;
			}
			ServerPlayer player = context.getSource().getPlayerOrException();
			Optional<Machine> optional = Targeting.machine(player, 10.0);
			if (optional.isEmpty()) {
				context.getSource().sendFailure(Text.red("Look at a machine within 10 blocks."));
				return 0;
			}
			Machine machine = optional.get();
			LuxSmpCore.machines.grantContentsToOwner(machine, machine.owner(), null);
			ServerPlayer owner = player.level().getServer() == null ? null
					: player.level().getServer().getPlayerList().getPlayer(machine.owner());
			if (owner != null) {
				Delivery.give(owner, new ItemStack(ModRegistry.machineItem(machine.type())), "admin_machine_removed");
			}
			ServerLevel level = player.level().getServer() == null ? null
					: player.level().getServer().getLevel(machine.dimension());
			if (level != null && level.isLoaded(machine.pos())) {
				BlockState state = level.getBlockState(machine.pos());
				if (state.getBlock() instanceof MachineBlock) {
					level.removeBlock(machine.pos(), false);
				}
			}
			LuxSmpCore.machines.remove(machine);
			context.getSource().sendSuccess(() -> Text.green("Machine removed safely."), true);
			return 1;
		}));

		return admin;
	}

	private static int giveMachine(CommandContext<CommandSourceStack> context, int amount)
			throws CommandSyntaxException {
		if (!requireAdmin(context.getSource())) {
			return 0;
		}
		ServerPlayer target = EntityArgument.getPlayer(context, "player");
		MachineType type = MachineType.parse(StringArgumentType.getString(context, "machine"));
		if (type == null) {
			context.getSource().sendFailure(Text.red("Unknown machine. Use WOODCUTTER, QUARRY, GREENHOUSE or MOB_COLLECTOR."));
			return 0;
		}
		for (int i = 0; i < amount; i++) {
			Delivery.give(target, new ItemStack(ModRegistry.machineItem(type)), "admin_give_machine");
		}
		context.getSource().sendSuccess(() -> Text.green("Gave " + amount + "x " + type.displayName()
				+ " to " + target.getGameProfile().name()), true);
		return amount;
	}

	private static int giveCrate(CommandContext<CommandSourceStack> context, int amount)
			throws CommandSyntaxException {
		if (!requireAdmin(context.getSource())) {
			return 0;
		}
		ServerPlayer target = EntityArgument.getPlayer(context, "player");
		String crateId = StringArgumentType.getString(context, "crate").toUpperCase(java.util.Locale.ROOT);
		LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes.crate(crateId);
		if (crate == null) {
			context.getSource().sendFailure(Text.red("Unknown crate. Configured crates: "
					+ String.join(", ", LuxSmpCore.lootBoxes.crateIds())));
			return 0;
		}
		LuxSmpCore.lootBoxes.grantCrate(target, crateId, amount, true);
		context.getSource().sendSuccess(() -> Text.green("Gave " + amount + "x " + crate.displayName
				+ " to " + target.getGameProfile().name()), true);
		return amount;
	}

	private static int giveCosmetic(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		if (!requireAdmin(context.getSource())) {
			return 0;
		}
		ServerPlayer target = EntityArgument.getPlayer(context, "player");
		String cosmeticId = StringArgumentType.getString(context, "cosmetic");
		CosmeticConfig cosmetic = LuxSmpCore.cosmetics.configFor(cosmeticId);
		if (cosmetic == null) {
			context.getSource().sendFailure(Text.red("Unknown cosmetic id."));
			return 0;
		}
		boolean unlocked = LuxSmpCore.cosmetics.unlock(target, cosmetic.id, "admin");
		if (!unlocked) {
			context.getSource().sendFailure(Text.red(target.getGameProfile().name()
					+ " already owns that cosmetic."));
			return 0;
		}
		context.getSource().sendSuccess(() -> Text.green("Unlocked " + cosmetic.displayName
				+ " for " + target.getGameProfile().name()), true);
		return 1;
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> duelTree() {
		com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> duel =
				Commands.literal("duel").executes(context -> {
					com.luxsmp.core.gui.DuelPlayerListMenu.open(context.getSource().getPlayerOrException());
					return 1;
				});
		duel.then(Commands.literal("accept")
				.then(Commands.argument("player", StringArgumentType.word())
						.executes(context -> duelAccept(context,
								StringArgumentType.getString(context, "player")))));
		duel.then(Commands.literal("decline")
				.then(Commands.argument("player", StringArgumentType.word())
						.executes(context -> duelDecline(context,
								StringArgumentType.getString(context, "player")))));
		duel.then(Commands.literal("cancel").executes(context -> {
			ServerPlayer player = context.getSource().getPlayerOrException();
			com.luxsmp.core.duel.DuelManager.CancelResult result = LuxSmpCore.duels == null
					? com.luxsmp.core.duel.DuelManager.CancelResult.NO_DUEL
					: LuxSmpCore.duels.cancelBy(player);
			switch (result) {
				case NO_DUEL -> {
					context.getSource().sendFailure(Text.red("You have no duel or challenge to cancel."));
					return 0;
				}
				case ALREADY_FIGHTING -> {
					context.getSource().sendFailure(Text.red(
							"That duel is already ACTIVE. Finish it, or leave and forfeit."));
					return 0;
				}
				default -> {
					player.sendSystemMessage(Text.green("Duel cancelled. Everything staked was returned."));
					return 1;
				}
			}
		}));
		duel.then(Commands.argument("player", EntityArgument.player()).executes(context -> {
			ServerPlayer player = context.getSource().getPlayerOrException();
			if (LuxSmpCore.week == null || !LuxSmpCore.week.pvpActive()) {
				context.getSource().sendFailure(Text.red("Duels only run during PvP Week."));
				return 0;
			}
			ServerPlayer target = EntityArgument.getPlayer(context, "player");
			if (target.getUUID().equals(player.getUUID())) {
				context.getSource().sendFailure(Text.red("You cannot duel yourself."));
				return 0;
			}
			com.luxsmp.core.gui.DuelMenu.open(player, target);
			return 1;
		}));
		return duel;
	}

	private static int duelAccept(CommandContext<CommandSourceStack> context, String challenger)
			throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		if (LuxSmpCore.week == null || !LuxSmpCore.week.pvpActive()) {
			context.getSource().sendFailure(Text.red("Duels only run during PvP Week."));
			return 0;
		}
		if (LuxSmpCore.duels == null
				|| LuxSmpCore.duels.pendingChallenge(player.getUUID(), challenger) == null) {
			context.getSource().sendFailure(Text.red("No pending challenge from " + challenger + "."));
			return 0;
		}
		com.luxsmp.core.gui.DuelAcceptMenu.open(player, challenger);
		return 1;
	}

	private static int duelDecline(CommandContext<CommandSourceStack> context, String challenger)
			throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		if (LuxSmpCore.duels == null || LuxSmpCore.duels.decline(player, challenger)
				== com.luxsmp.core.duel.DuelManager.DeclineResult.NO_CHALLENGE) {
			context.getSource().sendFailure(Text.red("No pending challenge from " + challenger + "."));
			return 0;
		}
		player.sendSystemMessage(Text.gray("Duel declined."));
		return 1;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> weekTree() {
		LiteralArgumentBuilder<CommandSourceStack> week = Commands.literal("week")
				.executes(LuxCommand::weekStatus);
		week.then(Commands.literal("status").executes(LuxCommand::weekStatus));
		week.then(Commands.literal("farming")
				.executes(context -> weekActivate(context, WeeklyMode.FARMING)));
		week.then(Commands.literal("pvp")
				.executes(context -> weekActivate(context, WeeklyMode.PVP)));
		week.then(Commands.literal("stop").executes(LuxCommand::weekStop));
		return week;
	}

	private static int weekStatus(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!requireAdmin(source)) {
			return 0;
		}
		if (LuxSmpCore.week == null) {
			source.sendFailure(Text.red("The weekly mode system is not ready."));
			return 0;
		}
		source.sendSuccess(() -> LuxSmpCore.week.statusComponent(), false);
		WeeklyMode mode = LuxSmpCore.week.mode();
		if (mode == WeeklyMode.NONE) {
			source.sendSuccess(() -> Text.gray("Activate one with /lux admin week farming or /lux admin week pvp."), false);
		} else {
			source.sendSuccess(() -> Text.gray("Started ").copy().append(Text.white(
					Text.formatDuration(System.currentTimeMillis() - LuxSmpCore.week.activatedAt()) + " ago")), false);
			source.sendSuccess(() -> Text.gray("Stop it with /lux admin week stop."), false);
		}
		return 1;
	}

	private static int weekActivate(CommandContext<CommandSourceStack> context, WeeklyMode mode) {
		CommandSourceStack source = context.getSource();
		if (!requireAdmin(source)) {
			return 0;
		}
		if (LuxSmpCore.week == null) {
			source.sendFailure(Text.red("The weekly mode system is not ready."));
			return 0;
		}
		WeeklyMode previous = LuxSmpCore.week.mode();
		if (previous == mode) {
			source.sendSuccess(() -> Text.yellow(mode.displayName() + " is already active."), false);
			return 1;
		}
		LuxSmpCore.week.activate(mode, actorName(source));
		broadcast(source, LuxSmpCore.week.mode(), previous);
		if (LuxSmpCore.announcements != null) {
			LuxSmpCore.announcements.announceAll(source.getServer());
		}
		source.sendSuccess(() -> Text.green(mode.displayName() + " activated."), true);
		return 1;
	}

	private static int weekStop(CommandContext<CommandSourceStack> context) {
		CommandSourceStack source = context.getSource();
		if (!requireAdmin(source)) {
			return 0;
		}
		if (LuxSmpCore.week == null) {
			source.sendFailure(Text.red("The weekly mode system is not ready."));
			return 0;
		}
		WeeklyMode previous = LuxSmpCore.week.mode();
		if (!LuxSmpCore.week.stop(actorName(source))) {
			source.sendSuccess(() -> Text.yellow("No weekly mode is active."), false);
			return 1;
		}
		broadcast(source, WeeklyMode.NONE, previous);
		source.sendSuccess(() -> Text.green(previous.displayName() + " stopped."), true);
		return 1;
	}

	private static void broadcast(CommandSourceStack source, WeeklyMode mode, WeeklyMode previous) {
		var server = source.getServer();
		if (server == null) {
			return;
		}
		if (previous != WeeklyMode.NONE && previous != mode) {
			server.getPlayerList().broadcastSystemMessage(
					Text.gold("[LuxSMP] ").copy().append(Text.gray(previous.displayName() + " has ended.")), false);
		}
		if (mode == WeeklyMode.NONE) {
			server.getPlayerList().broadcastSystemMessage(
					Text.gold("[LuxSMP] ").copy().append(Text.gray("No weekly mode is active.")), false);
			return;
		}
		server.getPlayerList().broadcastSystemMessage(Text.gold("[LuxSMP] ").copy()
				.append(Text.white(mode.displayName())).copy().append(Text.gray(" is now active — "
						+ mode.description())), false);
	}

	private static String actorName(CommandSourceStack source) {
		return source.getEntity() instanceof ServerPlayer player
				? player.getGameProfile().name() : "console";
	}

	private static int setHome(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		PlayerData data = LuxSmpCore.data.player(player.getUUID().toString(), player.getGameProfile().name());
		PlayerData.Home home = new PlayerData.Home();
		home.dimension = player.level().dimension().identifier().toString();
		home.x = player.getX();
		home.y = player.getY();
		home.z = player.getZ();
		home.yaw = player.getYRot();
		home.pitch = player.getXRot();
		data.home = home;
		LuxSmpCore.data.markDirty();
		player.sendSystemMessage(Text.green("Home set. Use a teleport token to return here."));
		return 1;
	}

	private static int setTrust(CommandContext<CommandSourceStack> context, boolean trust)
			throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		ServerPlayer target = EntityArgument.getPlayer(context, "player");
		Optional<Machine> optional = Targeting.machine(player, 10.0);
		if (optional.isEmpty()) {
			player.sendSystemMessage(Text.red("Look at a machine within 10 blocks."));
			return 0;
		}
		Machine machine = optional.get();
		if (!machine.isOwner(player.getUUID())) {
			player.sendSystemMessage(Text.red("Only the owner can manage trust."));
			return 0;
		}
		if (target.getUUID().equals(machine.owner())) {
			player.sendSystemMessage(Text.red("The owner already has full access."));
			return 0;
		}
		if (trust) {
			machine.trusted().add(target.getUUID());
		} else {
			machine.trusted().remove(target.getUUID());
		}
		LuxSmpCore.machines.persist();
		player.sendSystemMessage(Text.green((trust ? "Trusted " : "Removed trust for ")
				+ target.getGameProfile().name() + "."));
		return 1;
	}

	private static void printMachine(CommandSourceStack source, Machine machine) {
		source.sendSuccess(() -> Text.gold("--- Machine " + machine.id() + " ---"), false);
		source.sendSuccess(() -> Text.gray("Type: ").copy().append(Text.white(machine.type().name())), false);
		source.sendSuccess(() -> Text.gray("Owner: ").copy().append(Text.white(machine.owner().toString())), false);
		source.sendSuccess(() -> Text.gray("Location: ").copy().append(Text.white(
				machine.dimensionId() + " " + machine.pos().toShortString())), false);
		source.sendSuccess(() -> Text.gray("Level: ").copy().append(Text.white(String.valueOf(machine.level()))), false);
		source.sendSuccess(() -> Text.gray("Stored: ").copy().append(Text.white(machine.totalStored() + " / "
				+ LuxSmpCore.machines.capacity(machine))), false);
		source.sendSuccess(() -> Text.gray("Active: ").copy().append(Text.white(String.valueOf(machine.active()))), false);
	}

	private static boolean requireAdmin(CommandSourceStack source) {
		Permission permission = adminPermission();
		if (permission == null || source.permissions().hasPermission(permission)) {
			return true;
		}
		source.sendFailure(Text.red("You do not have permission to use LuxSMP admin commands."));
		return false;
	}

	private static void denyAdmin(CommandSourceStack source) {
		if (!requireAdmin(source)) {
			return;
		}
		source.sendSuccess(() -> Text.gold("LuxSMP admin commands: week, reload, give-machine, give-crate, "
				+ "give-cosmetic, machine-info, remove-machine"), false);
	}

	private static Permission adminPermission() {
		int level = LuxSmpCore.config == null ? 2 : LuxSmpCore.config.general.adminPermissionLevel;
		return switch (level) {
			case 0 -> null;
			case 1 -> Permissions.COMMANDS_MODERATOR;
			case 2 -> Permissions.COMMANDS_GAMEMASTER;
			case 3 -> Permissions.COMMANDS_ADMIN;
			default -> Permissions.COMMANDS_OWNER;
		};
	}
}
