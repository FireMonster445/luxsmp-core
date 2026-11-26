package com.luxsmp.core;

import com.luxsmp.core.boost.BoostManager;
import com.luxsmp.core.command.LuxCommand;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.consumable.ConsumableManager;
import com.luxsmp.core.cosmetic.CosmeticManager;
import com.luxsmp.core.duel.DuelManager;
import com.luxsmp.core.economy.EconomyManager;
import com.luxsmp.core.gui.CrateSpinMenu;
import com.luxsmp.core.lootbox.LootBoxManager;
import com.luxsmp.core.machine.Machine;
import com.luxsmp.core.machine.MachineManager;
import com.luxsmp.core.machine.MachineProductionManager;
import com.luxsmp.core.market.BlackMarketManager;
import com.luxsmp.core.polymer.CrateBlock;
import com.luxsmp.core.polymer.MachineBlock;
import com.luxsmp.core.polymer.ModRegistry;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.Text;
import com.luxsmp.core.week.BountyManager;
import com.luxsmp.core.week.BountyTags;
import com.luxsmp.core.week.WeeklyAnnouncer;
import com.luxsmp.core.week.WeeklyManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** LuxSMP Core entrypoint: config, persistence, managers and server event wiring. */
public final class LuxSmpCore implements ModInitializer {
	public static final String MOD_ID = "luxsmp";
	public static final Logger LOGGER = LoggerFactory.getLogger("LuxSMP Core");

	public static LuxConfig config;
	public static Path configDirectory;
	public static DataManager data;
	public static EconomyManager economy;
	public static MachineManager machines;
	public static MachineProductionManager production;
	public static BlackMarketManager market;
	public static BoostManager boosts;
	public static ConsumableManager consumables;
	public static CosmeticManager cosmetics;
	public static LootBoxManager lootBoxes;
	public static WeeklyManager week;
	public static BountyManager bounties;
	public static DuelManager duels;
	public static WeeklyAnnouncer announcements;
	public static BountyTags bountyTags;

	private static boolean eventsRegistered;
	private static int deliveryTick;

	@Override
	public void onInitialize() {
		configDirectory = FabricLoader.getInstance().getConfigDir().resolve("luxsmp-core");
		config = LuxConfig.load(configDirectory, LOGGER);
		List<String> problems = config.validate();
		if (!problems.isEmpty()) {
			LOGGER.error("LuxSMP configuration has {} problem(s):", problems.size());
			for (String problem : problems) {
				LOGGER.error(" - {}", problem);
			}
			LOGGER.error("Invalid values keep their defaults; the server continues to run.");
		}

		ModRegistry.register(LOGGER, config.general.resourcePackEnabled);

		data = new DataManager(LOGGER);
		economy = new EconomyManager(LOGGER, line -> data.appendTransaction(line));
		machines = new MachineManager(data, LOGGER, () -> config);
		production = new MachineProductionManager(machines, () -> config, LOGGER);
		market = new BlackMarketManager(data, economy, LOGGER, () -> config);
		boosts = new BoostManager(data, economy, LOGGER, () -> config);
		consumables = new ConsumableManager(data, LOGGER, () -> config);
		cosmetics = new CosmeticManager(data, LOGGER, () -> config);
		lootBoxes = new LootBoxManager(data, economy, LOGGER, () -> config);
		week = new WeeklyManager(data, LOGGER);
		bounties = new BountyManager(data, economy, LOGGER, () -> config);
		duels = new DuelManager(data, economy, LOGGER, () -> config);
		announcements = new WeeklyAnnouncer();
		bountyTags = new BountyTags();

		registerServerEvents();
		registerInteractionEvents();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				LuxCommand.register(dispatcher));
		LOGGER.info("LuxSMP Core initialised for Minecraft 26.3");
	}

	private void registerServerEvents() {
		if (eventsRegistered) {
			return;
		}
		eventsRegistered = true;

		ServerLifecycleEvents.SERVER_STARTING.register(this::onServerStarting);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			try {
				if (machines != null) {
					machines.persist();
				}
				if (data != null) {
					data.shutdown();
				}
			} catch (RuntimeException exception) {
				LOGGER.error("Failed to flush LuxSMP data during shutdown", exception);
			}
			if (bountyTags != null) {
				bountyTags.clear();
			}
			if (announcements != null) {
				announcements.clear();
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;				try {
				Delivery.deliverPending(player);
				lootBoxes.migrateStoredCrates(player);
				cosmetics.onJoin(player);
				if (announcements != null) {
					announcements.schedule(player);
				}
			} catch (RuntimeException exception) {
				LOGGER.error("Join tasks failed for {}", player.getGameProfile().name(), exception);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			try {
				cosmetics.onQuit(handler.player);
				if (duels != null) {
					duels.onDisconnect(handler.player);
				}
				if (bountyTags != null) {
					bountyTags.remove(handler.player.getUUID());
				}
			} catch (RuntimeException exception) {
				LOGGER.warn("Disconnect tasks failed", exception);
			}
		});
	}

	private void onServerStarting(MinecraftServer server) {
		try {
			data.init(server);
			week.load();
			BountyTags.sweep(server);
			machines.load();
			economy.init(server, config.economy);
			market.init();
			duels.load(server);
			LOGGER.info("LuxSMP Core ready: {} machines, {} market offers, {} cosmetics",
					machines.all().size(), market.offers().size(), config.cosmetics.cosmetics.size());
		} catch (RuntimeException exception) {
			LOGGER.error("LuxSMP Core failed to start; features will be disabled for this session", exception);
		}
	}

	private void onServerTick(MinecraftServer server) {
		try {
			CrateSpinMenu.tickAll(server);
			production.tick(server);
			duels.tick(server);
			announcements.tick(server);
			bountyTags.tick(server);
			data.tick(config.general.autosaveSeconds, server);
			int ticks = server.getTickCount();
			if (ticks % 20 == 0) {
				boosts.tick(server);
				cosmetics.tick(server);
			}
			if (++deliveryTick % 100 == 0) {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					Delivery.deliverPending(player);
				}
			}
		} catch (RuntimeException exception) {
			LOGGER.error("LuxSMP tick task failed", exception);
		}
	}

	private void registerInteractionEvents() {
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			if (level.getBlockState(hitResult.getBlockPos()).getBlock() instanceof CrateBlock crateBlock) {
				if (level.isClientSide()) {
					return InteractionResult.SUCCESS;
				}
				if (serverPlayer.isShiftKeyDown()) {
					return InteractionResult.PASS;
				}
				CrateSpinMenu.open(serverPlayer, crateBlock.crateId(), level.dimension(), hitResult.getBlockPos());
				return InteractionResult.SUCCESS;
			}
			if (!(level.getBlockState(hitResult.getBlockPos()).getBlock() instanceof MachineBlock)) {
				return InteractionResult.PASS;
			}
			if (level.isClientSide()) {
				return InteractionResult.SUCCESS;
			}
			Optional<Machine> machine = machines.at(level.dimension(), hitResult.getBlockPos());
			if (machine.isEmpty()) {
				serverPlayer.sendSystemMessage(Text.red("This machine has no saved data. Ask an admin to remove it."));
				return InteractionResult.FAIL;
			}
			if (!machine.get().canManage(serverPlayer.getUUID())) {
				serverPlayer.sendSystemMessage(Text.red("Only the owner and trusted players can use this machine."));
				return InteractionResult.FAIL;
			}
			com.luxsmp.core.gui.MachineMenu.open(serverPlayer, machine.get().id());
			return InteractionResult.SUCCESS;
		});

		PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
			if (level.isClientSide() || !(state.getBlock() instanceof MachineBlock)) {
				return true;
			}
			if (!(player instanceof ServerPlayer serverPlayer)) {
				return false;
			}
			Optional<Machine> machine = machines.at(level.dimension(), pos);
			if (machine.isEmpty()) {
				return true;
			}
			if (!machine.get().canManage(serverPlayer.getUUID())) {
				serverPlayer.sendSystemMessage(Text.red("You cannot break someone else's machine."));
				return false;
			}
			return true;
		});

		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
				return;
			}
			if (state.getBlock() instanceof CrateBlock crateBlock) {
				if (!serverPlayer.isCreative()) {
					Delivery.give(serverPlayer, new ItemStack(ModRegistry.crateItem(crateBlock.crateId())),
							"crate_pickup");
				}
				serverPlayer.sendSystemMessage(Text.green("Crate picked up."));
				return;
			}
			if (!(state.getBlock() instanceof MachineBlock)) {
				return;
			}
			Optional<Machine> optional = machines.at(level.dimension(), pos);
			if (optional.isEmpty()) {
				return;
			}
			Machine machine = optional.get();
			if (!machine.canManage(serverPlayer.getUUID())) {
				return;
			}
			machines.grantContentsToOwner(machine, machine.owner(), serverPlayer);
			if (!serverPlayer.isCreative()) {
				ItemStack item = new ItemStack(ModRegistry.machineItem(machine.type()));
				Delivery.give(serverPlayer, item, "machine_break");
			}
			machines.remove(machine);
			serverPlayer.sendSystemMessage(Text.green("Machine picked up."));
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			try {
				if (entity.level().isClientSide() || !(source.getEntity() instanceof ServerPlayer killer)) {
					return;
				}
				if (killer == entity) {
					return;
				}
				LivingEntity victim = entity;
				cosmetics.onKill(killer, victim);
				bounties.onKill(killer, victim);
				if (victim instanceof ServerPlayer deadPlayer) {
					duels.onDeath(deadPlayer);
				}
				boolean hostile = victim instanceof Monster;
				if (!config.lootboxes.gameplayDrops.onlyHostileMobs || hostile) {
					lootBoxes.onMobKill(killer);
				}
			} catch (RuntimeException exception) {
				LOGGER.error("Death reward task failed", exception);
			}
		});
	}

	/** Reloads the JSON configuration and clears derived caches. */
	public static synchronized List<String> reloadConfiguration() {
		LuxConfig reloaded = LuxConfig.load(configDirectory, LOGGER);
		List<String> problems = reloaded.validate();
		config = reloaded;
		if (production != null) {
			production.invalidateCaches();
		}
		if (market != null) {
			market.reload();
		}
		config.saveAll(LOGGER);
		return problems;
	}
}
