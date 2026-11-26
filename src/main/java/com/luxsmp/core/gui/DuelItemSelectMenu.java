package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.duel.DuelManager;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Picks item stacks for a duel wager. The screen is read-only: clicking a stack copies it into
 * the wager draft, and nothing is removed from the inventory until the duel is accepted.
 */
public final class DuelItemSelectMenu extends LuxMenu {
	private static final int STORAGE_SLOTS = 36;
	private static final int INFO = 4;
	private static final int DONE = 49;
	private static final int BACK = 53;

	private final String title;
	private final Runnable onBack;
	private final List<ItemStack> inventoryView;

	private DuelItemSelectMenu(int syncId, ServerPlayer player, String title, Runnable onBack) {
		super(syncId, player, 6);
		this.title = title;
		this.onBack = onBack;
		this.inventoryView = snapshot(player);
		refresh();
	}

	public static void open(ServerPlayer player, String title, Runnable onBack) {
		Menus.open(player, Component.literal(title).withStyle(ChatFormatting.GOLD), 6,
				(syncId, p, rows) -> new DuelItemSelectMenu(syncId, p, title, onBack));
	}

	private static List<ItemStack> snapshot(ServerPlayer player) {
		ItemStack[] slots = new ItemStack[STORAGE_SLOTS];
		for (int i = 0; i < STORAGE_SLOTS; i++) {
			slots[i] = player.getInventory().getItem(i).copy();
		}
		return List.of(slots);
	}

	@Override
	protected void build() {
		DuelManager duels = LuxSmpCore.duels;
		DuelManager.WagerDraft draft = duels == null ? new DuelManager.WagerDraft()
				: duels.draft(this.player.getUUID());
		label(INFO, "minecraft:chest", Text.gold(this.title),
				Text.gray("Selected stacks: ").copy().append(Text.white(String.valueOf(draft.items.size()))),
				Text.gray("Click a stack to add or remove it"),
				Text.darkGray("Nothing leaves your inventory until both accept"));

		HolderLookup.Provider registries = registries();
		for (int i = 0; i < STORAGE_SLOTS; i++) {
			ItemStack stack = i < this.inventoryView.size() ? this.inventoryView.get(i) : ItemStack.EMPTY;
			if (stack.isEmpty()) {
				continue;
			}
			ItemStack display = stack.copy();
			boolean selected = registries != null && isSelected(draft, stack, registries);
			named(display, Text.white(display.getHoverName().getString()),
					List.of(Text.gray("x" + display.getCount()),
							selected ? Text.green("Wagered — click to remove")
									: Text.yellow("Click to wager this stack")));
			set(i, display);
		}
		label(DONE, "minecraft:lime_dye", Text.green("Done"),
				Text.gray("Return to the duel screen"));
		label(BACK, "minecraft:arrow", Text.gold("Back"),
				Text.gray("Return without changing anything else"));
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		DuelManager duels = LuxSmpCore.duels;
		if (duels == null) {
			return;
		}
		if (slot == DONE || slot == BACK) {
			Runnable action = this.onBack;
			if (action != null) {
				action.run();
			} else {
				MainMenu.open(this.player);
			}
			return;
		}
		if (slot < 0 || slot >= STORAGE_SLOTS || slot >= this.inventoryView.size()) {
			return;
		}
		ItemStack source = this.inventoryView.get(slot);
		if (source.isEmpty()) {
			return;
		}
		HolderLookup.Provider registries = registries();
		if (registries == null) {
			this.player.sendSystemMessage(Text.red("Items cannot be selected right now."));
			return;
		}
		DuelManager.WagerDraft draft = duels.draft(this.player.getUUID());
		if (!removeSelected(draft, source, registries)) {
			draft.items.add(source.copy());
		}
		refresh();
	}

	private static boolean isSelected(DuelManager.WagerDraft draft, ItemStack stack,
			HolderLookup.Provider registries) {
		String key = ItemStacks.key(stack, registries);
		for (ItemStack selected : draft.items) {
			if (key.equals(ItemStacks.key(selected, registries))) {
				return true;
			}
		}
		return false;
	}

	/** Removes one matching selection; @return false when nothing matched. */
	private static boolean removeSelected(DuelManager.WagerDraft draft, ItemStack stack,
			HolderLookup.Provider registries) {
		String key = ItemStacks.key(stack, registries);
		for (int i = 0; i < draft.items.size(); i++) {
			if (key.equals(ItemStacks.key(draft.items.get(i), registries))) {
				draft.items.remove(i);
				return true;
			}
		}
		return false;
	}

	private HolderLookup.Provider registries() {
		var server = this.player.level().getServer();
		return server == null ? null : server.registryAccess();
	}
}
