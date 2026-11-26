package com.luxsmp.core.gui;

import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

/** Generic yes/no screen used before money is spent or a machine is removed. */
public final class ConfirmMenu extends LuxMenu {
	private static final int CONFIRM = 11;
	private static final int INFO = 13;
	private static final int CANCEL = 15;

	private final Component heading;
	private final List<Component> description;
	private final Runnable onConfirm;
	private final Runnable onCancel;

	private ConfirmMenu(int syncId, ServerPlayer player, Component heading, List<Component> description,
			Runnable onConfirm, Runnable onCancel) {
		super(syncId, player, 3);
		this.heading = heading;
		this.description = description;
		this.onConfirm = onConfirm;
		this.onCancel = onCancel;
		refresh();
	}

	public static void open(ServerPlayer player, Component heading, List<Component> description,
			Runnable onConfirm, Runnable onCancel) {
		Menus.open(player, heading, 3,
				(syncId, p, rows) -> new ConfirmMenu(syncId, p, heading, description, onConfirm, onCancel));
	}

	@Override
	protected void build() {
		label(INFO, "minecraft:paper", this.heading, this.description.toArray(new Component[0]));
		ItemStack confirm = new ItemStack(Items.CONCRETE.pick(DyeColor.LIME));
		named(confirm, Text.green("Confirm").withStyle(ChatFormatting.BOLD),
				List.of(Text.gray("Click to continue"), Text.darkGray("This cannot be undone")));
		set(CONFIRM, confirm);
		ItemStack cancel = new ItemStack(Items.CONCRETE.pick(DyeColor.RED));
		named(cancel, Text.red("Cancel"), List.of(Text.gray("Return without making changes")));
		set(CANCEL, cancel);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == CONFIRM) {
			Runnable action = this.onConfirm;
			if (action != null) {
				action.run();
			}
		} else if (slot == CANCEL) {
			Runnable action = this.onCancel;
			if (action != null) {
				action.run();
			} else {
				MainMenu.open(this.player);
			}
		}
	}
}
