package com.luxsmp.core.week;

import com.luxsmp.core.config.Defaults;
import com.luxsmp.core.config.WeeklyConfig;
import com.luxsmp.core.duel.DuelState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeeklyFeatureTest {
	@Test
	void modesParseFromCommandsAndDisk() {
		assertEquals(WeeklyMode.FARMING, WeeklyMode.parse("farming"));
		assertEquals(WeeklyMode.FARMING, WeeklyMode.parse("FARMING"));
		assertEquals(WeeklyMode.PVP, WeeklyMode.parse("pvp"));
		assertEquals(WeeklyMode.PVP, WeeklyMode.parse("PvP"));
		assertEquals(WeeklyMode.NONE, WeeklyMode.parse("none"));
		assertEquals(WeeklyMode.NONE, WeeklyMode.parse(""));
		assertEquals(WeeklyMode.NONE, WeeklyMode.parse(null));
		assertEquals(WeeklyMode.NONE, WeeklyMode.parse("not-a-mode"));
		assertTrue(WeeklyMode.FARMING.farming());
		assertFalse(WeeklyMode.FARMING.pvp());
		assertTrue(WeeklyMode.PVP.pvp());
	}

	@Test
	void duelStatesRoundTrip() {
		for (DuelState state : DuelState.values()) {
			assertEquals(state, DuelState.parse(state.name()));
			assertEquals(state, DuelState.parse(state.name().toLowerCase(java.util.Locale.ROOT)));
		}
		assertTrue(DuelState.PENDING.inProgress());
		assertTrue(DuelState.COUNTDOWN.inProgress());
		assertTrue(DuelState.ACTIVE.inProgress());
		assertFalse(DuelState.FINISHED.inProgress());
		assertFalse(DuelState.CANCELLED.inProgress());
	}

	@Test
	void bountyValuesScaleWithEntityToughness() {
		WeeklyConfig.Bounties bounties = Defaults.weekly().bounties;
		long zombie = bounties.valueFor("minecraft:zombie");
		long skeleton = bounties.valueFor("minecraft:skeleton");
		long creeper = bounties.valueFor("minecraft:creeper");
		long enderman = bounties.valueFor("minecraft:enderman");
		long blaze = bounties.valueFor("minecraft:blaze");
		long wither = bounties.valueFor("minecraft:wither");
		long warden = bounties.valueFor("minecraft:warden");
		long player = bounties.valueFor("minecraft:player");

		assertTrue(zombie > 0);
		assertTrue(skeleton >= zombie);
		assertTrue(creeper > skeleton);
		assertTrue(enderman >= creeper);
		assertTrue(blaze > creeper);
		assertTrue(wither > blaze);
		assertTrue(warden > wither);
		assertTrue(player > warden, "player kills must be worth more than any mob");
	}

	@Test
	void unlistedMobsDoNotPayABountyByDefault() {
		assertEquals(0L, Defaults.weekly().bounties.valueFor("minecraft:cow"));
		assertEquals(0L, Defaults.weekly().bounties.valueFor(""));
		assertEquals(0L, Defaults.weekly().bounties.valueFor(null));
	}

	@Test
	void invalidBountySettingsAreReported() {
		WeeklyConfig config = Defaults.weekly();
		config.bounties.playerKillBounty = -1L;
		config.bounties.maxBounty = 0L;
		config.bounties.leaderboardSize = 0;
		config.bounties.entityValues.put("minecraft:zombie", -5L);
		assertFalse(config.bounties.validate().isEmpty());
	}

	@Test
	void invalidDuelSettingsAreReported() {
		WeeklyConfig config = Defaults.weekly();
		config.duels.challengeExpirySeconds = 1;
		config.duels.countdownSeconds = 120;
		config.duels.moneyStep = 0L;
		config.duels.historyLimit = 1;
		assertFalse(config.duels.validate().isEmpty());
	}

	@Test
	void shippedDuelDefaultsArePlayable() {
		WeeklyConfig.Duels duels = Defaults.weekly().duels;
		assertTrue(duels.countdownSeconds > 0);
		assertTrue(duels.maxMoneyWager >= duels.moneyStep);
		assertTrue(duels.historyLimit >= 10);
		assertFalse(duels.arena.enabled, "an unconfigured arena must not teleport players");
	}
}
