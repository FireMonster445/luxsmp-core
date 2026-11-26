package com.luxsmp.core.duel;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LuxConfig;
import com.luxsmp.core.config.WeeklyConfig;
import com.luxsmp.core.economy.EconomyManager;
import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.storage.Stores;
import com.luxsmp.core.util.Delivery;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * PvP Week duels.
 *
 * <p>A challenge reserves nothing. When the target accepts, both money wagers are charged and
 * both item stakes are removed from the inventories <em>before</em> the duel can become ACTIVE.
 * Everything reserved is written to disk first, so a restart can always refund or pay it.</p>
 *
 * <p>Money and items are transferred at most once: the record is marked as paid and flushed
 * before the economy call, which means a crash can never pay the same stake twice.</p>
 */
public final class DuelManager {
	public enum ChallengeResult {
		SUCCESS,
		MODE_INACTIVE,
		SELF_TARGET,
		ALREADY_BUSY,
		TARGET_BUSY,
		INVALID_WAGER,
		ECONOMY_UNAVAILABLE,
		INSUFFICIENT_FUNDS
	}

	public enum AcceptResult {
		SUCCESS,
		MODE_INACTIVE,
		NO_CHALLENGE,
		EXPIRED,
		TARGET_BUSY,
		MISSING_ITEMS,
		ECONOMY_UNAVAILABLE,
		INSUFFICIENT_FUNDS,
		CANCELLED
	}

	public enum DeclineResult {
		SUCCESS,
		NO_CHALLENGE
	}

	public enum CancelResult {
		CANCELLED,
		NO_DUEL,
		ALREADY_FIGHTING
	}

	/** UI state for a challenge being built; never persisted and cleared as soon as it is used. */
	public static final class WagerDraft {
		public long money;
		public final List<ItemStack> items = new ArrayList<>();

		public void clear() {
			this.money = 0L;
			this.items.clear();
		}
	}

	private final DataManager data;
	private final EconomyManager economy;
	private final Logger logger;
	private final Supplier<LuxConfig> config;
	private final Map<UUID, WagerDraft> drafts = new HashMap<>();
	private MinecraftServer server;

	public DuelManager(DataManager data, EconomyManager economy, Logger logger, Supplier<LuxConfig> config) {
		this.data = data;
		this.economy = economy;
		this.logger = logger;
		this.config = config;
	}

	public WeeklyConfig.Duels settings() {
		LuxConfig current = this.config.get();
		return current == null ? null : current.weekly.duels;
	}

	/** Recovers interrupted duels after a restart. */
	public void load(MinecraftServer server) {
		this.server = server;
		Stores.DuelStore store = this.data.duels();
		if (store.duels == null) {
			store.duels = new ArrayList<>();
		}
		if (store.history == null) {
			store.history = new ArrayList<>();
		}
		boolean changed = false;
		for (DuelRecordView view : views()) {
			Stores.DuelRecord record = view.record();
			DuelState state = DuelState.parse(record.state);
			switch (state) {
				case PENDING, ACCEPTED -> {
					record.state = DuelState.CANCELLED.name();
					record.reason = "server_restart";
					record.endedAt = System.currentTimeMillis();
					record.refundPending = true;
					changed = true;
					attemptRefund(record);
				}
				case COUNTDOWN, ACTIVE -> {
					record.state = DuelState.CANCELLED.name();
					record.reason = "server_restart";
					record.endedAt = System.currentTimeMillis();
					record.refundPending = true;
					changed = true;
					attemptRefund(record);
				}
				case FINISHED -> {
					if (record.payoutPending) {
						attemptPayout(record);
					} else {
						archive(record);
					}
					changed = true;
				}
				default -> {
				}
			}
		}
		if (changed) {
			this.data.markDirty();
			this.data.flushBlocking();
		}
		this.logger.info("Duel manager ready: {} open duel(s), {} in history",
				store.duels.size(), store.history.size());
	}

	/** Snapshot wrapper so the loop can remove records safely. */
	private record DuelRecordView(Stores.DuelRecord record) {
	}

	private List<DuelRecordView> views() {
		List<DuelRecordView> views = new ArrayList<>();
		for (Stores.DuelRecord record : new ArrayList<>(this.data.duels().duels)) {
			if (record != null) {
				views.add(new DuelRecordView(record));
			}
		}
		return views;
	}

	public WagerDraft draft(UUID playerId) {
		return this.drafts.computeIfAbsent(playerId, key -> new WagerDraft());
	}

	public void clearDraft(UUID playerId) {
		this.drafts.remove(playerId);
	}

	public List<Stores.DuelRecord> openDuels() {
		return List.copyOf(this.data.duels().duels);
	}

	/** The duel keeping this player busy, if any. */
	public Stores.DuelRecord busyDuel(UUID playerId) {
		if (playerId == null) {
			return null;
		}
		String id = playerId.toString();
		for (Stores.DuelRecord record : this.data.duels().duels) {
			if (record == null || !DuelState.parse(record.state).inProgress()) {
				continue;
			}
			if (id.equals(record.challenger) || id.equals(record.target)) {
				return record;
			}
		}
		return null;
	}

	public Stores.DuelRecord pendingChallenge(UUID targetId, String challengerName) {
		if (targetId == null || challengerName == null || challengerName.isBlank()) {
			return null;
		}
		String target = targetId.toString();
		String needle = challengerName.trim();
		for (Stores.DuelRecord record : this.data.duels().duels) {
			if (record == null || DuelState.parse(record.state) != DuelState.PENDING) {
				continue;
			}
			if (!target.equals(record.target)) {
				continue;
			}
			if (needle.equalsIgnoreCase(record.challengerName) || needle.equals(record.challenger)) {
				return record;
			}
		}
		return null;
	}

	public ChallengeResult challenge(ServerPlayer challenger, ServerPlayer target, long money,
			List<ItemStack> items) {
		if (LuxSmpCore.week == null || !LuxSmpCore.week.pvpActive()) {
			return ChallengeResult.MODE_INACTIVE;
		}
		if (challenger.getUUID().equals(target.getUUID())) {
			return ChallengeResult.SELF_TARGET;
		}
		WeeklyConfig.Duels settings = settings();
		if (settings == null) {
			return ChallengeResult.INVALID_WAGER;
		}
		if (money < 0L || money > settings.maxMoneyWager) {
			return ChallengeResult.INVALID_WAGER;
		}
		if (busyDuel(challenger.getUUID()) != null) {
			return ChallengeResult.ALREADY_BUSY;
		}
		if (busyDuel(target.getUUID()) != null) {
			return ChallengeResult.TARGET_BUSY;
		}
		HolderLookup.Provider registries = registries(challenger);
		List<ItemStack> stakes = items == null ? List.of() : items;
		if (!owns(challenger, stakes, registries)) {
			return ChallengeResult.INVALID_WAGER;
		}
		if (money > 0L) {
			if (this.economy == null || !this.economy.available()) {
				return ChallengeResult.ECONOMY_UNAVAILABLE;
			}
			if (!this.economy.canAfford(challenger.getUUID(), money)) {
				return ChallengeResult.INSUFFICIENT_FUNDS;
			}
		}
		Stores.DuelRecord record = new Stores.DuelRecord();
		record.id = UUID.randomUUID().toString();
		record.state = DuelState.PENDING.name();
		record.challenger = challenger.getUUID().toString();
		record.challengerName = challenger.getGameProfile().name();
		record.target = target.getUUID().toString();
		record.targetName = target.getGameProfile().name();
		record.proposedMoney = money;
		record.challengerRequested = encode(stakes, registries);
		record.createdAt = System.currentTimeMillis();
		this.data.duels().duels.add(record);
		clearDraft(challenger.getUUID());
		clearDraft(target.getUUID());
		persistQuietly();

		target.sendSystemMessage(Text.gold("Duel challenge from ").copy()
				.append(Text.white(record.challengerName))
				.copy().append(Text.gray(" — wager: "))
				.copy().append(Text.green(money <= 0L ? "no money" : format(money)))
				.copy().append(Text.gray(record.challengerRequested.isEmpty() ? "" : " plus items")));
		target.sendSystemMessage(Text.yellow("Accept with /lux duel accept " + record.challengerName
				+ " or decline with /lux duel decline " + record.challengerName));
		challenger.sendSystemMessage(Text.green("Challenge sent to " + record.targetName + "."));
		return ChallengeResult.SUCCESS;
	}

	public AcceptResult accept(ServerPlayer target, String challengerName, List<ItemStack> targetItems) {
		if (LuxSmpCore.week == null || !LuxSmpCore.week.pvpActive()) {
			return AcceptResult.MODE_INACTIVE;
		}
		Stores.DuelRecord record = pendingChallenge(target.getUUID(), challengerName);
		if (record == null) {
			return AcceptResult.NO_CHALLENGE;
		}
		WeeklyConfig.Duels settings = settings();
		if (settings == null) {
			return AcceptResult.CANCELLED;
		}
		if (System.currentTimeMillis() - record.createdAt > Math.max(5, settings.challengeExpirySeconds) * 1000L) {
			cancel(record, "expired");
			return AcceptResult.EXPIRED;
		}
		ServerPlayer challenger = online(record.challenger);
		if (challenger == null) {
			cancel(record, "challenger_offline");
			return AcceptResult.CANCELLED;
		}
		if (busyDuel(target.getUUID()) != record) {
			return AcceptResult.TARGET_BUSY;
		}
		long money = Math.max(0L, Math.min(record.proposedMoney, settings.maxMoneyWager));
		if (money > 0L) {
			if (this.economy == null || !this.economy.available()) {
				return AcceptResult.ECONOMY_UNAVAILABLE;
			}
			if (!this.economy.canAfford(challenger.getUUID(), money)
					|| !this.economy.canAfford(target.getUUID(), money)) {
				return AcceptResult.INSUFFICIENT_FUNDS;
			}
			if (!this.economy.charge(challenger.getUUID(), money, "duel_wager")) {
				return AcceptResult.INSUFFICIENT_FUNDS;
			}
			if (!this.economy.charge(target.getUUID(), money, "duel_wager")) {
				this.economy.refund(challenger.getUUID(), money, "duel_refund");
				return AcceptResult.INSUFFICIENT_FUNDS;
			}
		}

		HolderLookup.Provider registries = registries(target);
		if (registries == null) {
			if (money > 0L) {
				this.economy.refund(challenger.getUUID(), money, "duel_refund");
				this.economy.refund(target.getUUID(), money, "duel_refund");
			}
			cancel(record, "server_not_ready");
			return AcceptResult.CANCELLED;
		}
		List<Stores.DuelWager> challengerTaken = takeStacks(challenger, decode(record.challengerRequested, registries));
		List<Stores.DuelWager> targetTaken = challengerTaken == null ? null
				: takeStacks(target, targetItems == null ? List.of() : targetItems);
		if (challengerTaken == null || targetTaken == null) {
			if (challengerTaken != null) {
				returnStacks(challenger, challengerTaken);
			}
			if (money > 0L) {
				this.economy.refund(challenger.getUUID(), money, "duel_refund");
				this.economy.refund(target.getUUID(), money, "duel_refund");
			}
			// Everything was returned here already, so the record must not refund again.
			record.challengerMoney = 0L;
			record.targetMoney = 0L;
			record.challengerItems = new ArrayList<>();
			record.targetItems = new ArrayList<>();
			cancel(record, "missing_items");
			this.logger.warn("Duel {} cancelled: a participant no longer had the staked items", record.id);
			return AcceptResult.MISSING_ITEMS;
		}

		long now = System.currentTimeMillis();
		record.challengerMoney = money;
		record.targetMoney = money;
		record.challengerItems = challengerTaken;
		record.targetItems = targetTaken;
		record.acceptedAt = now;
		record.countdownEndsAt = 0L;
		record.state = DuelState.ACCEPTED.name();
		persistBlocking();
		clearDraft(challenger.getUUID());
		clearDraft(target.getUUID());

		teleport(record, challenger, target);
		challenger.sendSystemMessage(Text.green("Duel accepted. Both stakes are locked in."));
		target.sendSystemMessage(Text.green("Duel accepted. Both stakes are locked in."));
		broadcast(Text.gold(record.challengerName + " and " + record.targetName + " are duelling for ")
				.copy().append(Text.green(money <= 0L ? "bragging rights" : format(money * 2L))));
		return AcceptResult.SUCCESS;
	}

	public DeclineResult decline(ServerPlayer target, String challengerName) {
		Stores.DuelRecord record = pendingChallenge(target.getUUID(), challengerName);
		if (record == null) {
			return DeclineResult.NO_CHALLENGE;
		}
		cancel(record, "declined");
		return DeclineResult.SUCCESS;
	}

	/**
	 * Cancels a challenge or a duel that has not started yet. An ACTIVE duel can only end by a
	 * death, a disconnect forfeit or the timeout, so a losing player cannot refund themselves.
	 */
	public CancelResult cancelBy(ServerPlayer player) {
		Stores.DuelRecord record = busyDuel(player.getUUID());
		if (record == null) {
			return CancelResult.NO_DUEL;
		}
		if (DuelState.parse(record.state) == DuelState.ACTIVE) {
			return CancelResult.ALREADY_FIGHTING;
		}
		cancel(record, "cancelled_by_player");
		return CancelResult.CANCELLED;
	}

	public void tick(MinecraftServer server) {
		this.server = server;
		long now = System.currentTimeMillis();
		WeeklyConfig.Duels settings = settings();
		boolean pvpActive = LuxSmpCore.week != null && LuxSmpCore.week.pvpActive();
		for (DuelRecordView view : views()) {
			Stores.DuelRecord record = view.record();
			DuelState state = DuelState.parse(record.state);
			if (!pvpActive && state.inProgress()) {
				cancel(record, "mode_stopped");
				continue;
			}
			switch (state) {
				case ACCEPTED -> beginCountdown(record, settings);
				case PENDING -> {
					long expiry = settings == null ? 60_000L
							: Math.max(5, settings.challengeExpirySeconds) * 1000L;
					if (now - record.createdAt > expiry) {
						cancel(record, "expired");
					}
				}
				case COUNTDOWN -> {
					if (now >= record.countdownEndsAt) {
						record.state = DuelState.ACTIVE.name();
						record.startedAt = now;
						persistQuietly();
						message(record.challenger, Text.green("The duel is now ACTIVE. Fight!"));
						message(record.target, Text.green("The duel is now ACTIVE. Fight!"));
					}
				}
				case ACTIVE -> {
					if (bothOffline(record)) {
						cancel(record, "both_offline");
					} else if (settings != null && record.startedAt > 0L
							&& now - record.startedAt > Math.max(1, settings.maxDuelMinutes) * 60_000L) {
						cancel(record, "timeout");
					}
				}
					case FINISHED -> {
						if (record.payoutPending) {
							attemptPayout(record);
						} else {
							archive(record);
						}
					}
					case CANCELLED -> {
					if (record.refundPending) {
						attemptRefund(record);
					} else {
						archive(record);
					}
				}
				default -> {
				}
			}
		}
	}

	public void onDeath(ServerPlayer dead) {
		Stores.DuelRecord record = busyDuel(dead.getUUID());
		if (record == null) {
			return;
		}
		DuelState state = DuelState.parse(record.state);
		if (state == DuelState.PENDING || state == DuelState.ACCEPTED
				|| state == DuelState.COUNTDOWN) {
			cancel(record, "death_before_start");
			return;
		}
		if (state != DuelState.ACTIVE) {
			return;
		}
		String winner = otherSide(record, dead.getUUID());
		if (winner == null) {
			cancel(record, "invalid_state");
			return;
		}
		finish(record, winner);
	}

	public void onDisconnect(ServerPlayer player) {
		Stores.DuelRecord record = busyDuel(player.getUUID());
		if (record == null) {
			return;
		}
		DuelState state = DuelState.parse(record.state);
		if (state == DuelState.ACTIVE) {
			WeeklyConfig.Duels settings = settings();
			if (settings != null && settings.forfeitOnDisconnect) {
				String winner = otherSide(record, player.getUUID());
				if (winner != null) {
					finish(record, winner);
					message(winner, Text.green("Your opponent left the duel. You win!"));
					return;
				}
			}
		}
		cancel(record, "disconnect");
	}

	// ------------------------------------------------------------------ lifecycle

	/** Moves an accepted duel into its countdown, or straight to ACTIVE when it is zero. */
	private void beginCountdown(Stores.DuelRecord record, WeeklyConfig.Duels settings) {
		long countdown = settings == null ? 0L : Math.max(0, settings.countdownSeconds) * 1000L;
		long now = System.currentTimeMillis();
		record.countdownEndsAt = now + countdown;
		if (countdown == 0L) {
			record.state = DuelState.ACTIVE.name();
			record.startedAt = now;
		} else {
			record.state = DuelState.COUNTDOWN.name();
		}
		persistQuietly();
		if (countdown == 0L) {
			message(record.challenger, Text.green("The duel is now ACTIVE. Fight!"));
			message(record.target, Text.green("The duel is now ACTIVE. Fight!"));
		} else {
			message(record.challenger, Text.gold("Duel starts in " + countdown / 1000L + "s."));
			message(record.target, Text.gold("Duel starts in " + countdown / 1000L + "s."));
		}
	}

	private void finish(Stores.DuelRecord record, String winnerId) {
		record.state = DuelState.FINISHED.name();
		record.winner = winnerId;
		record.winnerName = nameOf(record, winnerId);
		record.endedAt = System.currentTimeMillis();
		record.payoutPending = true;
		attemptPayout(record);
		persistBlocking();
	}

	private void cancel(Stores.DuelRecord record, String reason) {
		if (!DuelState.parse(record.state).inProgress()) {
			return;
		}
		record.state = DuelState.CANCELLED.name();
		record.reason = reason;
		record.endedAt = System.currentTimeMillis();
		record.refundPending = record.challengerMoney > 0L || record.targetMoney > 0L
				|| !record.challengerItems.isEmpty() || !record.targetItems.isEmpty();
		if (!record.refundPending) {
			archive(record);
			persistQuietly();
			return;
		}
		attemptRefund(record);
		persistBlocking();
	}

	private void attemptPayout(Stores.DuelRecord record) {
		UUID winner = parseId(record.winner);
		if (winner == null) {
			record.payoutPending = false;
			archive(record);
			persistQuietly();
			return;
		}
		long prize = Math.max(0L, record.challengerMoney) + Math.max(0L, record.targetMoney);
		List<Stores.DuelWager> items = new ArrayList<>(record.challengerItems);
		items.addAll(record.targetItems);
		if (prize > 0L && (this.economy == null || !this.economy.available())) {
			record.payoutAttempts++;
			return;
		}
		// At-most-once: the record is durably marked as paid before the deposit happens.
		record.payoutPending = false;
		this.data.markDirty();
		this.data.flushBlocking();
		if (prize > 0L && !this.economy.depositReward(winner, prize, "duel_prize")) {
			record.payoutPending = true;
			record.payoutAttempts++;
			persistBlocking();
			this.logger.warn("Duel {} prize of {} could not be paid yet; retrying", record.id, prize);
			return;
		}
		giveStacks(winner, nameOf(record, record.winner), items);
		record.challengerMoney = 0L;
		record.targetMoney = 0L;
		record.challengerItems = new ArrayList<>();
		record.targetItems = new ArrayList<>();
		archive(record);
		this.data.markDirty();
		persistQuietly();
		message(record.winner, Text.gold("You won the duel! Prize: ")
				.copy().append(Text.green(prize <= 0L ? "items" : format(prize))));
	}

	private void attemptRefund(Stores.DuelRecord record) {
		boolean moneyNeeded = record.challengerMoney > 0L || record.targetMoney > 0L;
		if (moneyNeeded && (this.economy == null || !this.economy.available())) {
			record.payoutAttempts++;
			return;
		}
		if (moneyNeeded && (parseId(record.challenger) == null || parseId(record.target) == null)) {
			this.logger.error("Duel {} has an unreadable player id; refusing to refund it", record.id);
			return;
		}
		if (record.challengerMoney > 0L && !record.challengerRefunded) {
			record.challengerRefunded = true;
			this.data.markDirty();
			this.data.flushBlocking();
			if (!this.economy.refund(parseId(record.challenger), record.challengerMoney, "duel_refund")) {
				record.challengerRefunded = false;
				record.payoutAttempts++;
				this.data.markDirty();
				persistQuietly();
				return;
			}
		}
		if (record.targetMoney > 0L && !record.targetRefunded) {
			record.targetRefunded = true;
			this.data.markDirty();
			this.data.flushBlocking();
			if (!this.economy.refund(parseId(record.target), record.targetMoney, "duel_refund")) {
				record.targetRefunded = false;
				record.payoutAttempts++;
				this.data.markDirty();
				persistQuietly();
				return;
			}
		}
		giveStacks(parseId(record.challenger), record.challengerName, record.challengerItems);
		giveStacks(parseId(record.target), record.targetName, record.targetItems);
		record.challengerMoney = 0L;
		record.targetMoney = 0L;
		record.challengerItems = new ArrayList<>();
		record.targetItems = new ArrayList<>();
		record.refundPending = false;
		archive(record);
		this.data.markDirty();
		persistQuietly();
	}

	private void archive(Stores.DuelRecord record) {
		Stores.DuelStore store = this.data.duels();
		store.duels.remove(record);
		WeeklyConfig.Duels settings = settings();
		int limit = settings == null ? 100 : Math.max(10, settings.historyLimit);
		store.history.add(0, record);
		while (store.history.size() > limit) {
			store.history.remove(store.history.size() - 1);
		}
		this.data.markDirty();
	}

	// ------------------------------------------------------------------ item stakes

	private List<Stores.DuelWager> encode(List<ItemStack> stacks, HolderLookup.Provider registries) {
		List<Stores.DuelWager> encoded = new ArrayList<>();
		if (stacks == null || registries == null) {
			return encoded;
		}
		for (ItemStack stack : stacks) {
			if (stack == null || stack.isEmpty()) {
				continue;
			}
			Stores.DuelWager wager = new Stores.DuelWager();
			wager.item = ItemStacks.idOf(stack);
			wager.count = stack.getCount();
			wager.data = ItemStacks.encode(stack, registries);
			encoded.add(wager);
		}
		return encoded;
	}

	private List<ItemStack> decode(List<Stores.DuelWager> wagers, HolderLookup.Provider registries) {
		List<ItemStack> stacks = new ArrayList<>();
		if (wagers == null || registries == null) {
			return stacks;
		}
		for (Stores.DuelWager wager : wagers) {
			if (wager == null || wager.count <= 0) {
				continue;
			}
			ItemStack stack = ItemStacks.decode(wager.data, registries);
			if (stack.isEmpty()) {
				stack = ItemStacks.stack(wager.item, Math.max(1, wager.count));
			}
			if (!stack.isEmpty()) {
				stacks.add(stack.copyWithCount(Math.max(1, wager.count)));
			}
		}
		return stacks;
	}

	private boolean owns(ServerPlayer player, List<ItemStack> wanted, HolderLookup.Provider registries) {
		if (wanted == null || wanted.isEmpty()) {
			return true;
		}
		if (registries == null) {
			return false;
		}
		Map<String, Integer> required = new LinkedHashMap<>();
		for (ItemStack stack : wanted) {
			if (stack == null || stack.isEmpty()) {
				continue;
			}
			required.merge(ItemStacks.key(stack, registries), stack.getCount(), Integer::sum);
		}
		Map<String, Integer> available = new HashMap<>();
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty()) {
				available.merge(ItemStacks.key(stack, registries), stack.getCount(), Integer::sum);
			}
		}
		for (Map.Entry<String, Integer> entry : required.entrySet()) {
			if (available.getOrDefault(entry.getKey(), 0) < entry.getValue()) {
				return false;
			}
		}
		return true;
	}

	/** Removes the requested stacks, or returns null when the player no longer has them. */
	private List<Stores.DuelWager> takeStacks(ServerPlayer player, List<ItemStack> wanted) {
		List<Stores.DuelWager> taken = new ArrayList<>();
		if (wanted == null || wanted.isEmpty()) {
			return taken;
		}
		HolderLookup.Provider registries = registries(player);
		if (registries == null || !owns(player, wanted, registries)) {
			return null;
		}
		Map<String, Integer> remaining = new LinkedHashMap<>();
		for (ItemStack stack : wanted) {
			if (stack != null && !stack.isEmpty()) {
				remaining.merge(ItemStacks.key(stack, registries), stack.getCount(), Integer::sum);
			}
		}
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			String key = ItemStacks.key(stack, registries);
			Integer need = remaining.get(key);
			if (need == null || need <= 0) {
				continue;
			}
			int amount = Math.min(need, stack.getCount());
			ItemStack removed = stack.copyWithCount(amount);
			stack.shrink(amount);
			if (stack.isEmpty()) {
				inventory.setItem(i, ItemStack.EMPTY);
			}
			taken.addAll(encode(List.of(removed), registries));
			remaining.put(key, need - amount);
		}
		return taken;
	}

	/** Returns stakes to their owner, queueing them when the player is offline or full. */
	private void giveStacks(UUID playerId, String playerName, List<Stores.DuelWager> wagers) {
		if (playerId == null || wagers == null || wagers.isEmpty()) {
			return;
		}
		HolderLookup.Provider registries = this.server == null ? null : this.server.registryAccess();
		if (registries == null) {
			this.logger.error("Cannot return duel stakes to {}: no registry access", playerName);
			return;
		}
		ServerPlayer online = online(playerId.toString());
		List<ItemStack> stacks = decode(wagers, registries);
		for (ItemStack stack : stacks) {
			if (stack.isEmpty()) {
				continue;
			}
			if (online != null) {
				Delivery.give(online, stack, "duel_stake");
			} else {
				Delivery.queueOffline(playerId, playerName, stack, "duel_stake", registries);
			}
		}
	}

	private void returnStacks(ServerPlayer player, List<Stores.DuelWager> wagers) {
		if (player == null) {
			return;
		}
		HolderLookup.Provider registries = registries(player);
		if (registries == null) {
			return;
		}
		for (ItemStack stack : decode(wagers, registries)) {
			Delivery.give(player, stack, "duel_stake");
		}
	}

	// ------------------------------------------------------------------ arena

	private void teleport(Stores.DuelRecord record, ServerPlayer challenger, ServerPlayer target) {
		WeeklyConfig.Duels settings = settings();
		if (settings == null || !settings.arena.enabled || this.server == null) {
			return;
		}
		ServerLevel level;
		try {
			level = this.server.getLevel(ResourceKey.create(Registries.DIMENSION,
					Identifier.parse(settings.arena.world)));
		} catch (RuntimeException exception) {
			this.logger.error("Invalid duel arena world '{}'", settings.arena.world, exception);
			return;
		}
		if (level == null) {
			this.logger.warn("Duel arena world '{}' is not loaded; duelling in place", settings.arena.world);
			return;
		}
		challenger.teleportTo(level, settings.arena.challengerX, settings.arena.challengerY,
				settings.arena.challengerZ, Set.<Relative>of(), settings.arena.yaw, 0.0f, true);
		target.teleportTo(level, settings.arena.targetX, settings.arena.targetY,
				settings.arena.targetZ, Set.<Relative>of(), settings.arena.yaw, 0.0f, true);
		message(record.challenger, Text.gray("You were moved to the duel arena."));
		message(record.target, Text.gray("You were moved to the duel arena."));
	}

	// ------------------------------------------------------------------ helpers

	private HolderLookup.Provider registries(ServerPlayer player) {
		MinecraftServer current = player.level().getServer();
		if (current != null) {
			this.server = current;
		} else if (this.server == null) {
			return null;
		}
		return this.server == null ? null : this.server.registryAccess();
	}

	private ServerPlayer online(String uuid) {
		UUID id = parseId(uuid);
		if (id == null || this.server == null) {
			return null;
		}
		return this.server.getPlayerList().getPlayer(id);
	}

	private void message(String uuid, net.minecraft.network.chat.Component message) {
		ServerPlayer player = online(uuid);
		if (player != null) {
			player.sendSystemMessage(message);
		}
	}

	private void broadcast(net.minecraft.network.chat.Component message) {
		if (this.server != null) {
			this.server.getPlayerList().broadcastSystemMessage(message, false);
		}
	}

	private boolean bothOffline(Stores.DuelRecord record) {
		return online(record.challenger) == null && online(record.target) == null;
	}

	private static String otherSide(Stores.DuelRecord record, UUID playerId) {
		String id = playerId.toString();
		if (id.equals(record.challenger)) {
			return record.target;
		}
		if (id.equals(record.target)) {
			return record.challenger;
		}
		return null;
	}

	private static String nameOf(Stores.DuelRecord record, String uuid) {
		if (uuid == null) {
			return "";
		}
		if (uuid.equals(record.challenger)) {
			return record.challengerName;
		}
		if (uuid.equals(record.target)) {
			return record.targetName;
		}
		return "";
	}

	private static UUID parseId(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return UUID.fromString(value);
		} catch (IllegalArgumentException exception) {
			return null;
		}
	}

	private String format(long amount) {
		return this.economy == null || !this.economy.available()
				? Text.formatNumber(amount) : this.economy.format(amount);
	}

	private void persistQuietly() {
		this.data.markDirty();
		this.data.saveAsync();
	}

	private void persistBlocking() {
		this.data.markDirty();
		this.data.flushBlocking();
	}

	/** Duel history, newest first. */
	public List<Stores.DuelRecord> history() {
		return List.copyOf(this.data.duels().history);
	}

	/** Small helper so screens can format a state without importing the enum twice. */
	public static String stateLabel(Stores.DuelRecord record) {
		DuelState state = DuelState.parse(record.state);
		return state.name().toLowerCase(Locale.ROOT);
	}

	/** True when duels teleport to a configured arena. */
	public boolean arenaConfigured() {
		WeeklyConfig.Duels settings = settings();
		return settings != null && settings.arena.enabled;
	}
}
