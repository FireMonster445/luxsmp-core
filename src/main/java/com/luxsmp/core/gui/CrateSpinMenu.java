package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LootBoxesConfig;
import com.luxsmp.core.lootbox.LootBoxManager;
import com.luxsmp.core.polymer.CrateBlock;
import com.luxsmp.core.reward.RewardService;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Placed-crate screen: a roll button and a nine-slot line whose center slot is the reward. */
public final class CrateSpinMenu extends LuxMenu {
	private enum State {
		IDLE,
		SPINNING,
		RESULT,
		ERROR
	}

	private static final int[] LINE_SLOTS = {18, 19, 20, 21, 22, 23, 24, 25, 26};
	private static final int POINTER_TOP = 13;
	private static final int POINTER_BOTTOM = 31;
	private static final int ROLL = 40;
	private static final int BACK = 49;
	private static final int MAIN = 53;
	private static final int SEQUENCE_LENGTH = 50;
	private static final int FINAL_FRAME = SEQUENCE_LENGTH - LINE_SLOTS.length;
	private static final int CENTER_INDEX = LINE_SLOTS.length / 2;
	private static final List<CrateSpinMenu> ACTIVE = new ArrayList<>();

	private final String crateId;
	private final ResourceKey<Level> dimension;
	private final BlockPos pos;
	private final Random random = new Random();
	private List<LootBoxesConfig.CrateReward> display;
	private List<LootBoxesConfig.CrateReward> sequence = List.of();
	private LootBoxManager.SelectedReward selected;
	private State state = State.IDLE;
	private String failure = "";
	private int frame;
	private int delay;

	private CrateSpinMenu(int syncId, ServerPlayer player, String crateId, ResourceKey<Level> dimension,
			BlockPos pos) {
		super(syncId, player, 6);
		this.crateId = crateId;
		this.dimension = dimension;
		this.pos = pos.immutable();
		this.display = randomLine();
		ACTIVE.add(this);
		refresh();
	}

	public static void open(ServerPlayer player, String crateId, ResourceKey<Level> dimension, BlockPos pos) {
		LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes == null ? null : LuxSmpCore.lootBoxes.crate(crateId);
		String name = crate == null ? "Crate" : crate.displayName;
		Menus.open(player, Component.literal(name).withStyle(ChatFormatting.GOLD), 6,
				(syncId, p, rows) -> new CrateSpinMenu(syncId, p, crateId, dimension, pos));
	}

	public static void tickAll(MinecraftServer server) {
		for (CrateSpinMenu menu : new ArrayList<>(ACTIVE)) {
			if (menu.player.isRemoved() || menu.player.containerMenu != menu) {
				ACTIVE.remove(menu);
				continue;
			}
			menu.tick();
		}
	}

	@Override
	protected void build() {
		LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes == null ? null : LuxSmpCore.lootBoxes.crate(this.crateId);
		if (crate == null) {
			label(22, "minecraft:barrier", Text.red("This crate is not configured"));
			backButton(BACK);
			return;
		}
		label(4, "minecraft:chest", Text.gold(crate.displayName),
				Text.gray("Place a crate block, then press Roll"),
				Text.gray("The item in the middle is your reward"),
				Text.darkGray("The crate block is consumed when the roll finishes"));
		label(POINTER_TOP, "minecraft:lime_stained_glass_pane", Text.green("▼"),
				Text.gray("Center"));
		label(POINTER_BOTTOM, "minecraft:lime_stained_glass_pane", Text.green("▲"),
				Text.gray("Center"));

		for (int i = 0; i < LINE_SLOTS.length; i++) {
			if (i >= this.display.size()) {
				continue;
			}
			LootBoxesConfig.CrateReward reward = this.display.get(i);
			ItemStack icon = iconFor(reward);
			if (i == CENTER_INDEX && this.state == State.RESULT) {
				named(icon, Text.gold(reward.displayName), List.of(
						Text.green("You won this reward"),
						Text.gray(RewardService.describe(reward.type, reward.value, reward.amount))));
			}
			set(LINE_SLOTS[i], icon);
		}

		switch (this.state) {
			case IDLE -> label(ROLL, "minecraft:lime_dye", Text.green("Roll"),
					Text.gray("Uses this crate block"),
					Text.gray("The center item is the reward"),
					Text.yellow("Click to roll"));
			case SPINNING -> label(ROLL, "minecraft:clock", Text.gold("Spinning..."),
					Text.gray("Watch the center slot"));
			case RESULT -> label(ROLL, "minecraft:barrier", Text.gray("Crate consumed"),
					Text.gray("Close this screen to continue"));
			case ERROR -> label(ROLL, "minecraft:barrier", Text.red("Roll failed"),
					Text.gray(this.failure),
					Text.gray("The crate block was not consumed"));
		}
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK || slot == MAIN) {
			this.player.closeContainer();
			MainMenu.open(this.player);
			return;
		}
		if (slot == ROLL && this.state == State.IDLE) {
			startRoll();
		}
	}

	private void startRoll() {
		if (LuxSmpCore.lootBoxes == null) {
			fail("The crate system is unavailable.");
			return;
		}
		ServerLevel level = level();
		if (level == null || !level.isLoaded(this.pos)
				|| !(level.getBlockState(this.pos).getBlock() instanceof CrateBlock block)
				|| !block.crateId().equalsIgnoreCase(this.crateId)) {
			fail("The crate block is no longer there.");
			return;
		}
		List<LootBoxesConfig.CrateReward> pool = LuxSmpCore.lootBoxes.rewards(this.crateId);
		if (pool.isEmpty()) {
			fail("This crate has no rewards configured.");
			return;
		}
		LootBoxManager.SelectedReward pick = LuxSmpCore.lootBoxes.selectReward(this.player, this.crateId);
		if (pick == null) {
			fail("This crate has no rewards configured.");
			return;
		}
		this.selected = pick;
		List<LootBoxesConfig.CrateReward> built = new ArrayList<>(SEQUENCE_LENGTH);
		for (int i = 0; i < SEQUENCE_LENGTH; i++) {
			built.add(pool.get(this.random.nextInt(pool.size())));
		}
		built.set(SEQUENCE_LENGTH - 5, pick.reward());
		this.sequence = List.copyOf(built);
		this.frame = 0;
		this.delay = 1;
		this.display = new ArrayList<>(this.sequence.subList(0, LINE_SLOTS.length));
		this.state = State.SPINNING;
		this.failure = "";
		refresh();
		playSpinSound(0.6f);
	}

	private void tick() {
		if (this.state != State.SPINNING) {
			return;
		}
		if (this.delay > 0) {
			this.delay--;
			return;
		}
		if (this.frame >= FINAL_FRAME) {
			finishRoll();
			return;
		}
		this.frame++;
		this.display = new ArrayList<>(this.sequence.subList(this.frame, this.frame + LINE_SLOTS.length));
		this.delay = this.frame >= FINAL_FRAME ? 20 : delayFor(this.frame);
		refresh();
		playSpinSound(0.35f);
	}

	private void finishRoll() {
		if (this.selected == null) {
			fail("No reward was selected.");
			return;
		}
		ServerLevel level = level();
		if (level == null || !level.isLoaded(this.pos)
				|| !(level.getBlockState(this.pos).getBlock() instanceof CrateBlock block)
				|| !block.crateId().equalsIgnoreCase(this.crateId)) {
			fail("The crate block is no longer there.");
			return;
		}
		BlockState oldState = level.getBlockState(this.pos);
		if (!level.removeBlock(this.pos, false)) {
			fail("The crate block could not be consumed.");
			return;
		}
		if (!LuxSmpCore.lootBoxes.grantSelected(this.player, this.crateId, this.selected)) {
			level.setBlockAndUpdate(this.pos, oldState);
			fail("The reward could not be granted; the crate block was returned.");
			return;
		}
		this.state = State.RESULT;
		this.display = new ArrayList<>(this.sequence.subList(FINAL_FRAME, FINAL_FRAME + LINE_SLOTS.length));
		refresh();
		String extra = this.selected.guaranteed() ? " (guaranteed)" : "";
		this.player.sendSystemMessage(Text.green("You won ").copy().append(Text.gold(
				this.selected.reward().displayName + extra)));
		level.playSound(null, this.pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0f, 1.4f);
	}

	private void fail(String message) {
		this.failure = message;
		this.state = State.ERROR;
		refresh();
		this.player.sendSystemMessage(Text.red(message));
	}

	private ServerLevel level() {
		MinecraftServer server = this.player.level().getServer();
		return server == null ? null : server.getLevel(this.dimension);
	}

	private List<LootBoxesConfig.CrateReward> randomLine() {
		List<LootBoxesConfig.CrateReward> result = new ArrayList<>(LINE_SLOTS.length);
		if (LuxSmpCore.lootBoxes == null) {
			return result;
		}
		List<LootBoxesConfig.CrateReward> pool = LuxSmpCore.lootBoxes.rewards(this.crateId);
		if (pool.isEmpty()) {
			return result;
		}
		for (int i = 0; i < LINE_SLOTS.length; i++) {
			result.add(pool.get(this.random.nextInt(pool.size())));
		}
		return result;
	}

	private static int delayFor(int frame) {
		if (frame < 15) {
			return 1;
		}
		if (frame < 25) {
			return 2;
		}
		if (frame < 33) {
			return 3;
		}
		return 4;
	}

	private void playSpinSound(float volume) {
		this.player.level().playSound(null, this.player.getX(), this.player.getY(), this.player.getZ(),
				SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, volume,
				0.8f + this.random.nextFloat() * 0.4f);
	}

	private static ItemStack iconFor(LootBoxesConfig.CrateReward reward) {
		ItemStack stack = RewardService.icon(reward.type, reward.value);
		if (stack.isEmpty()) {
			stack = new ItemStack(Items.PAPER);
		}
		return named(stack, Text.gold(reward.displayName), List.of(
				Text.gray(RewardService.describe(reward.type, reward.value, reward.amount))));
	}

	@Override
	public void removed(net.minecraft.world.entity.player.Player player) {
		ACTIVE.remove(this);
		super.removed(player);
	}
}
