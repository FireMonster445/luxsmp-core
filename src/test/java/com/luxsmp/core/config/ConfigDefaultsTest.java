package com.luxsmp.core.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigDefaultsTest {
	@Test
	void shippedDefaultsAreValid() {
		assertTrue(new GeneralConfig().validate().isEmpty());
		assertTrue(new EconomyConfig().validate().isEmpty());
		assertTrue(Defaults.machines().validate().isEmpty());
		assertTrue(Defaults.market().validate().isEmpty());
		assertTrue(Defaults.boosts().validate().isEmpty());
		assertTrue(Defaults.consumables().validate().isEmpty());
		assertTrue(Defaults.cosmetics().validate().isEmpty());
		assertTrue(Defaults.lootboxes().validate().isEmpty());
		assertTrue(Defaults.weekly().validate().isEmpty());
	}

	@Test
	void machinesHaveThreeLevelsAndPositiveWeights() {
		MachinesConfig machines = Defaults.machines();
		assertEquals(4, machines.types.size());
		for (MachinesConfig.MachineTypeConfig type : machines.types.values()) {
			assertEquals(3, type.levels.size());
			assertTrue(type.levels.get(2).storage > type.levels.get(0).storage);
			assertTrue(type.levels.get(2).ratePerMinute > type.levels.get(0).ratePerMinute);
			int total = 0;
			for (MachinesConfig.DropEntry drop : type.drops) {
				total += drop.weight;
			}
			assertTrue(total > 0);
		}
	}

	@Test
	void quarryOresAreRarerThanStone() {
		MachinesConfig machines = Defaults.machines();
		MachinesConfig.MachineTypeConfig quarry = machines.types.get("QUARRY");
		int cobble = weightOf(quarry.drops, "minecraft:cobblestone");
		int iron = weightOf(quarry.drops, "minecraft:raw_iron");
		int gold = weightOf(quarry.drops, "minecraft:raw_gold");
		assertTrue(cobble > iron);
		assertTrue(iron > gold);
		assertTrue(gold > 0);
	}

	@Test
	void cratesUseValidGuaranteedFlags() {
		LootBoxesConfig config = Defaults.lootboxes();
		assertEquals(3, config.crates.size());
		for (LootBoxesConfig.CrateConfig crate : config.crates.values()) {
			if (crate.guaranteedAfterOpens > 0) {
				assertTrue(crate.rewards.stream().anyMatch(reward -> reward.guaranteed));
			}
		}
	}

	@Test
	void invalidValuesAreReported() {
		MachinesConfig machines = Defaults.machines();
		machines.types.get("WOODCUTTER").levels.get(0).storage = 0;
		machines.types.get("WOODCUTTER").drops = new java.util.ArrayList<>();
		List<String> problems = machines.validate();
		assertFalse(problems.isEmpty());
		assertTrue(problems.stream().anyMatch(problem -> problem.contains("storage")));
	}

	@Test
	void cosmeticsArePurelyVisualTypes() {
		for (CosmeticsConfig.CosmeticConfig cosmetic : Defaults.cosmetics().cosmetics) {
			assertTrue(List.of("PARTICLE", "TITLE", "JOIN_EFFECT", "KILL_EFFECT", "VICTORY_EFFECT")
					.contains(cosmetic.type));
		}
	}

	private static int weightOf(List<MachinesConfig.DropEntry> drops, String item) {
		for (MachinesConfig.DropEntry drop : drops) {
			if (drop.item.equals(item)) {
				return drop.weight;
			}
		}
		return 0;
	}
}
