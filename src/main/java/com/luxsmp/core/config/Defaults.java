package com.luxsmp.core.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Sensible default values shipped as JSON when a config file is missing. */
public final class Defaults {
	private Defaults() {
	}

	public static MachinesConfig machines() {
		MachinesConfig config = new MachinesConfig();
		config.maxMachinesPerPlayer = 8;
		config.productionIntervalSeconds = 60;
		config.maxOfflineProductionHours = 12;

		MachinesConfig.MachineTypeConfig woodcutter = new MachinesConfig.MachineTypeConfig();
		woodcutter.displayName = "Woodcutter";
		woodcutter.icon = "minecraft:iron_axe";
		woodcutter.purchasePrice = 5_000L;
		woodcutter.levels = List.of(
				level(12.0, 200, 7_500L),
				level(24.0, 400, 15_000L),
				level(48.0, 800, 0L));
		woodcutter.drops = List.of(
				drop("minecraft:oak_log", 26, 1),
				drop("minecraft:spruce_log", 20, 1),
				drop("minecraft:birch_log", 16, 1),
				drop("minecraft:jungle_log", 12, 1),
				drop("minecraft:acacia_log", 11, 1),
				drop("minecraft:dark_oak_log", 9, 1),
				drop("minecraft:mangrove_log", 4, 1),
				drop("minecraft:cherry_log", 2, 1));
		config.types.put("WOODCUTTER", woodcutter);

		MachinesConfig.MachineTypeConfig quarry = new MachinesConfig.MachineTypeConfig();
		quarry.displayName = "Quarry";
		quarry.icon = "minecraft:diamond_pickaxe";
		quarry.purchasePrice = 10_000L;
		quarry.levels = List.of(
				level(10.0, 250, 15_000L),
				level(20.0, 500, 30_000L),
				level(40.0, 1_000, 0L));
		quarry.drops = List.of(
				drop("minecraft:cobblestone", 40, 1),
				drop("minecraft:stone", 22, 1),
				drop("minecraft:deepslate", 15, 1),
				drop("minecraft:coal", 12, 1),
				drop("minecraft:raw_copper", 6, 1),
				drop("minecraft:raw_iron", 3, 1),
				drop("minecraft:raw_gold", 1, 1));
		config.types.put("QUARRY", quarry);

		MachinesConfig.MachineTypeConfig greenhouse = new MachinesConfig.MachineTypeConfig();
		greenhouse.displayName = "Greenhouse";
		greenhouse.icon = "minecraft:wheat";
		greenhouse.purchasePrice = 7_500L;
		greenhouse.levels = List.of(
				level(14.0, 220, 10_000L),
				level(28.0, 440, 20_000L),
				level(56.0, 880, 0L));
		greenhouse.drops = List.of(
				drop("minecraft:wheat", 30, 1),
				drop("minecraft:carrot", 24, 1),
				drop("minecraft:potato", 22, 1),
				drop("minecraft:beetroot", 14, 1),
				drop("minecraft:sugar_cane", 10, 1));
		config.types.put("GREENHOUSE", greenhouse);

		MachinesConfig.MachineTypeConfig collector = new MachinesConfig.MachineTypeConfig();
		collector.displayName = "Mob Collector";
		collector.icon = "minecraft:bone";
		collector.purchasePrice = 9_000L;
		collector.levels = List.of(
				level(8.0, 200, 12_000L),
				level(16.0, 400, 24_000L),
				level(32.0, 800, 0L));
		collector.drops = List.of(
				drop("minecraft:bone", 30, 1),
				drop("minecraft:string", 25, 1),
				drop("minecraft:rotten_flesh", 22, 1),
				drop("minecraft:gunpowder", 15, 1),
				drop("minecraft:spider_eye", 8, 1));
		config.types.put("MOB_COLLECTOR", collector);
		return config;
	}

	private static MachinesConfig.LevelConfig level(double rate, int storage, long upgradeCost) {
		MachinesConfig.LevelConfig level = new MachinesConfig.LevelConfig();
		level.ratePerMinute = rate;
		level.storage = storage;
		level.upgradeCost = upgradeCost;
		return level;
	}

	private static MachinesConfig.DropEntry drop(String item, int weight, int amount) {
		MachinesConfig.DropEntry entry = new MachinesConfig.DropEntry();
		entry.item = item;
		entry.weight = weight;
		entry.amount = amount;
		return entry;
	}

	public static MarketConfig market() {
		MarketConfig config = new MarketConfig();
		config.rotationHours = 168;
		config.offersPerRotation = 8;
		config.offers = new ArrayList<>(List.of(
				offer("xp_boost_30", "XP Booster (30m)", "minecraft:experience_bottle", "COMMON", 2_500L, 12,
						"BOOST", "xp", 0),
				offer("mining_boost_30", "Mining Booster (30m)", "minecraft:golden_pickaxe", "COMMON", 2_000L, 12,
						"BOOST", "mining", 0),
				offer("repair_token", "Repair Token", "minecraft:anvil", "COMMON", 1_500L, 16,
						"CONSUMABLE", "repair_token", 0),
				offer("common_crate", "Common Crate", "minecraft:chest", "COMMON", 2_500L, 8,
						"CRATE", "COMMON", 0),
				offer("teleport_token", "Teleport Token", "minecraft:ender_pearl", "RARE", 3_000L, 6,
						"CONSUMABLE", "teleport_token", 0),
				offer("rare_crate", "Rare Crate", "minecraft:ender_chest", "RARE", 8_000L, 4,
						"CRATE", "RARE", 0),
				offer("upgrade_token", "Machine Upgrade Token", "minecraft:netherite_ingot", "RARE", 12_000L, 3,
						"MACHINE_UPGRADE_TOKEN", "", 0),
				offer("legendary_crate", "Legendary Crate", "minecraft:beacon", "LEGENDARY", 20_000L, 2,
						"CRATE", "LEGENDARY", 0),
				offer("sparkle_cosmetic", "Sparkle Aura", "minecraft:glowstone_dust", "RARE", 9_000L, 3,
						"COSMETIC", "sparkle", 0),
				offer("pocket_money", "Pocket Money", "minecraft:gold_ingot", "COMMON", 1_000L, -1,
						"MONEY", "", 1_500)));
		return config;
	}

	private static MarketConfig.OfferConfig offer(String id, String name, String icon, String rarity, long price,
			int stock, String rewardType, String rewardId, int amount) {
		MarketConfig.OfferConfig offer = new MarketConfig.OfferConfig();
		offer.id = id;
		offer.displayName = name;
		offer.icon = icon;
		offer.rarity = rarity;
		offer.price = price;
		offer.stock = stock;
		offer.reward.type = rewardType;
		offer.reward.id = rewardId;
		offer.reward.amount = amount == 0 ? 1 : amount;
		return offer;
	}

	public static BoostsConfig boosts() {
		BoostsConfig config = new BoostsConfig();
		config.refreshIntervalSeconds = 5;
		config.maxStackingMinutes = 180;
		config.boosts = new ArrayList<>(List.of(
				boost("mining", "Mining Boost", "minecraft:golden_pickaxe", "minecraft:haste", 0, 30, 2_000L, 1.0),
				boost("speed", "Speed Boost", "minecraft:sugar", "minecraft:speed", 0, 30, 1_800L, 1.0),
				boost("night_vision", "Night Vision", "minecraft:golden_carrot", "minecraft:night_vision", 0, 45, 1_500L, 1.0),
				boost("xp", "XP Boost", "minecraft:experience_bottle", "", 0, 30, 2_500L, 1.5)));
		return config;
	}

	private static BoostsConfig.BoostConfig boost(String id, String name, String icon, String effect, int amplifier,
			int minutes, long price, double xpMultiplier) {
		BoostsConfig.BoostConfig boost = new BoostsConfig.BoostConfig();
		boost.id = id;
		boost.displayName = name;
		boost.icon = icon;
		boost.effect = effect;
		boost.amplifier = amplifier;
		boost.durationMinutes = minutes;
		boost.price = price;
		boost.xpMultiplier = xpMultiplier;
		return boost;
	}

	public static ConsumablesConfig consumables() {
		ConsumablesConfig config = new ConsumablesConfig();
		ConsumablesConfig.TokenConfig repair = new ConsumablesConfig.TokenConfig();
		repair.displayName = "Repair Token";
		repair.icon = "minecraft:anvil";
		repair.price = 1_500L;
		repair.repairFraction = 1.0;
		repair.destinations = new ArrayList<>();
		config.tokens.put("repair_token", repair);

		ConsumablesConfig.TokenConfig teleport = new ConsumablesConfig.TokenConfig();
		teleport.displayName = "Teleport Token";
		teleport.icon = "minecraft:ender_pearl";
		teleport.price = 3_000L;
		teleport.destinations = new ArrayList<>(List.of("HOME", "SPAWN"));
		teleport.cooldownSeconds = 10;
		config.tokens.put("teleport_token", teleport);
		return config;
	}

	public static CosmeticsConfig cosmetics() {
		CosmeticsConfig config = new CosmeticsConfig();
		config.particleIntervalTicks = 20;
		config.maxParticlesPerEmission = 4;
		config.cosmetics = new ArrayList<>(List.of(
				cosmetic("sparkle", "Sparkle Aura", "PARTICLE", "minecraft:glowstone_dust",
						"minecraft:happy_villager", "", "COMMON", 3_000L, 0, "A gentle golden shimmer."),
				cosmetic("frost", "Frost Aura", "PARTICLE", "minecraft:snowball",
						"minecraft:snowflake", "", "RARE", 6_000L, 0, "Cold air follows you."),
				cosmetic("veteran", "Veteran", "TITLE", "minecraft:name_tag",
						"", "&6Veteran", "RARE", 5_000L, 0, "A golden title before your name."),
				cosmetic("founder", "Founder", "TITLE", "minecraft:gold_block",
						"", "&bFounder", "LEGENDARY", 15_000L, 0, "Only for the earliest settlers."),
				cosmetic("join_flame", "Blazing Arrival", "JOIN_EFFECT", "minecraft:blaze_powder",
						"minecraft:flame", "", "RARE", 7_500L, 0, "Arrive in a ring of fire."),
				cosmetic("join_soul", "Soul Arrival", "JOIN_EFFECT", "minecraft:soul_torch",
						"minecraft:soul", "", "RARE", 7_500L, 0, "Arrive on a whisper of souls."),
				cosmetic("kill_soul", "Soul Reaper", "KILL_EFFECT", "minecraft:soul_lantern",
						"minecraft:soul", "", "EPIC", 12_000L, 0, "Souls rise from your fallen foes."),
				cosmetic("victory_totem", "Totem Victory", "VICTORY_EFFECT", "minecraft:totem_of_undying",
						"minecraft:totem_of_undying", "", "LEGENDARY", 18_000L, 0, "A totem burst on player kills."),
				cosmetic("temp_shamrock", "Shamrock Aura", "PARTICLE", "minecraft:emerald",
						"minecraft:happy_villager", "", "COMMON", 1_000L, 72, "A weekend-only green shimmer.")));
		return config;
	}

	private static CosmeticsConfig.CosmeticConfig cosmetic(String id, String name, String type, String icon,
			String particle, String title, String rarity, long price, int durationHours, String description) {
		CosmeticsConfig.CosmeticConfig cosmetic = new CosmeticsConfig.CosmeticConfig();
		cosmetic.id = id;
		cosmetic.displayName = name;
		cosmetic.type = type;
		cosmetic.icon = icon;
		cosmetic.particle = particle;
		cosmetic.title = title;
		cosmetic.rarity = rarity;
		cosmetic.price = price;
		cosmetic.durationHours = durationHours;
		cosmetic.description = description;
		return cosmetic;
	}

	public static LootBoxesConfig lootboxes() {
		LootBoxesConfig config = new LootBoxesConfig();

		LootBoxesConfig.CrateConfig common = new LootBoxesConfig.CrateConfig();
		common.displayName = "Common Crate";
		common.icon = "minecraft:chest";
		common.price = 2_500L;
		common.guaranteedAfterOpens = 10;
		common.duplicateRefund = 150L;
		common.rewards = new ArrayList<>(List.of(
				reward("common_money_1", "150 Coins", "MONEY", "", 150, 45, false),
				reward("common_money_2", "400 Coins", "MONEY", "", 400, 20, false),
				reward("common_repair", "Repair Token", "TOKEN", "repair_token", 1, 12, false),
				reward("common_crate", "Common Crate", "CRATE", "COMMON", 1, 8, false),
				reward("common_speed", "Speed Boost", "BOOST", "speed", 1, 9, false),
				reward("common_sparkle", "Sparkle Aura", "COSMETIC", "sparkle", 1, 5, false),
				reward("common_guaranteed_crate", "Bonus Rare Crate", "CRATE", "RARE", 1, 1, true)));
		config.crates.put("COMMON", common);

		LootBoxesConfig.CrateConfig rare = new LootBoxesConfig.CrateConfig();
		rare.displayName = "Rare Crate";
		rare.icon = "minecraft:ender_chest";
		rare.price = 8_000L;
		rare.guaranteedAfterOpens = 8;
		rare.duplicateRefund = 400L;
		rare.rewards = new ArrayList<>(List.of(
				reward("rare_money_1", "1,000 Coins", "MONEY", "", 1_000, 40, false),
				reward("rare_money_2", "2,500 Coins", "MONEY", "", 2_500, 18, false),
				reward("rare_teleport", "Teleport Token", "TOKEN", "teleport_token", 2, 12, false),
				reward("rare_crate", "Rare Crate", "CRATE", "RARE", 1, 10, false),
				reward("rare_xp", "XP Boost", "BOOST", "xp", 1, 10, false),
				reward("rare_frost", "Frost Aura", "COSMETIC", "frost", 1, 6, false),
				reward("rare_join", "Blazing Arrival", "COSMETIC", "join_flame", 1, 3, false),
				reward("rare_guaranteed_legendary", "Legendary Crate", "CRATE", "LEGENDARY", 1, 1, true)));
		config.crates.put("RARE", rare);

		LootBoxesConfig.CrateConfig legendary = new LootBoxesConfig.CrateConfig();
		legendary.displayName = "Legendary Crate";
		legendary.icon = "minecraft:beacon";
		legendary.price = 20_000L;
		legendary.guaranteedAfterOpens = 5;
		legendary.duplicateRefund = 1_000L;
		legendary.rewards = new ArrayList<>(List.of(
				reward("legendary_money_1", "5,000 Coins", "MONEY", "", 5_000, 35, false),
				reward("legendary_money_2", "10,000 Coins", "MONEY", "", 10_000, 15, false),
				reward("legendary_upgrade", "Machine Upgrade Token", "ITEM", "luxsmp:machine_upgrade_token", 1, 15, false),
				reward("legendary_legendary_crate", "Legendary Crate", "CRATE", "LEGENDARY", 1, 10, false),
				reward("legendary_victory", "Totem Victory", "COSMETIC", "victory_totem", 1, 8, false),
				reward("legendary_kill", "Soul Reaper", "COSMETIC", "kill_soul", 1, 8, false),
				reward("legendary_founder", "Founder Title", "COSMETIC", "founder", 1, 8, false),
				reward("legendary_guaranteed", "Founder Title (Guaranteed)", "COSMETIC", "founder", 1, 1, true)));
		config.crates.put("LEGENDARY", legendary);

		config.gameplayDrops.enabled = true;
		config.gameplayDrops.chance = 0.02;
		config.gameplayDrops.crate = "COMMON";
		config.gameplayDrops.onlyHostileMobs = true;
		return config;
	}

	private static LootBoxesConfig.CrateReward reward(String id, String name, String type, String value, int amount,
			int weight, boolean guaranteed) {
		LootBoxesConfig.CrateReward reward = new LootBoxesConfig.CrateReward();
		reward.id = id;
		reward.displayName = name;
		reward.type = type;
		reward.value = value;
		reward.amount = amount;
		reward.weight = weight;
		reward.guaranteed = guaranteed;
		return reward;
	}

	public static WeeklyConfig weekly() {
		WeeklyConfig config = new WeeklyConfig();
		config.bounties.defaultMobBounty = 0L;
		config.bounties.playerKillBounty = 2_500L;
		config.bounties.maxBounty = 1_000_000L;
		config.bounties.playerKillCooldownMinutes = 30;
		config.bounties.announceGains = true;
		config.bounties.leaderboardSize = 10;
		config.bounties.entityValues = new LinkedHashMap<>();
		config.bounties.entityValues.put("minecraft:zombie", 20L);
		config.bounties.entityValues.put("minecraft:husk", 20L);
		config.bounties.entityValues.put("minecraft:drowned", 25L);
		config.bounties.entityValues.put("minecraft:skeleton", 25L);
		config.bounties.entityValues.put("minecraft:stray", 30L);
		config.bounties.entityValues.put("minecraft:spider", 25L);
		config.bounties.entityValues.put("minecraft:creeper", 60L);
		config.bounties.entityValues.put("minecraft:enderman", 60L);
		config.bounties.entityValues.put("minecraft:witch", 70L);
		config.bounties.entityValues.put("minecraft:piglin_brute", 80L);
		config.bounties.entityValues.put("minecraft:blaze", 90L);
		config.bounties.entityValues.put("minecraft:ghast", 90L);
		config.bounties.entityValues.put("minecraft:elder_guardian", 250L);
		config.bounties.entityValues.put("minecraft:wither", 1_200L);
		config.bounties.entityValues.put("minecraft:ender_dragon", 1_500L);
		config.bounties.entityValues.put("minecraft:warden", 2_000L);

		config.duels.challengeExpirySeconds = 60;
		config.duels.countdownSeconds = 10;
		config.duels.maxMoneyWager = 500_000L;
		config.duels.moneyStep = 1_000L;
		config.duels.forfeitOnDisconnect = true;
		config.duels.maxDuelMinutes = 30;
		config.duels.historyLimit = 100;
		config.duels.arena.enabled = false;
		config.duels.arena.world = "minecraft:overworld";
		config.duels.arena.challengerX = 0.5;
		config.duels.arena.challengerY = 64.0;
		config.duels.arena.challengerZ = 0.5;
		config.duels.arena.targetX = 20.5;
		config.duels.arena.targetY = 64.0;
		config.duels.arena.targetZ = 0.5;
		return config;
	}

	static Map<String, String> notes() {
		return new LinkedHashMap<>();
	}
}
