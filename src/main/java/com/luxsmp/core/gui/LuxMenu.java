package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/**
 * Base class for every LuxSMP screen.
 *
 * <p>All clicks are intercepted. {@code super.clicked} is never called, so no slot can be
 * picked up, quick-moved, swapped, dropped or dragged. Each screen treats specific slots
 * as buttons and refreshes the whole container afterwards so the client cannot keep a
 * predicted item movement.</p>
 */
public abstract class LuxMenu extends ChestMenu {
	protected final ServerPlayer player;
	protected final SimpleContainer container;
	protected final int rows;
	private long lastClickAt;

	protected LuxMenu(int syncId, ServerPlayer player, int rows) {
		this(syncId, player, new SimpleContainer(rows * 9), rows);
	}

	private LuxMenu(int syncId, ServerPlayer player, SimpleContainer container, int rows) {
		super(typeFor(rows), syncId, player.getInventory(), container, rows);
		this.player = player;
		this.container = container;
		this.rows = rows;
	}

	private static MenuType<ChestMenu> typeFor(int rows) {
		return switch (rows) {
			case 1 -> MenuType.GENERIC_9x1;
			case 2 -> MenuType.GENERIC_9x2;
			case 3 -> MenuType.GENERIC_9x3;
			case 4 -> MenuType.GENERIC_9x4;
			case 5 -> MenuType.GENERIC_9x5;
			default -> MenuType.GENERIC_9x6;
		};
	}

	/** Fills the container with the screen contents and resends it to the client. */
	protected final void refresh() {
		int size = this.container.getContainerSize();
		ItemStack filler = filler();
		for (int i = 0; i < size; i++) {
			this.container.setItem(i, filler.copy());
		}
		this.build();
		this.sendAllDataToRemote();
	}

	protected abstract void build();

	@Override
	public void clicked(int slotId, int button, ContainerInput input, Player clicker) {
		if (!(clicker instanceof ServerPlayer serverPlayer) || serverPlayer != this.player) {
			resync();
			return;
		}
		long cooldown = LuxSmpCore.config == null ? 250L : Math.max(0L, LuxSmpCore.config.general.menuClickCooldownMs);
		long now = System.currentTimeMillis();
		if (now - this.lastClickAt < cooldown) {
			resync();
			return;
		}
		this.lastClickAt = now;
		boolean shift = input == ContainerInput.QUICK_MOVE;
		if (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE) {
			try {
				this.onClick(slotId, button, shift);
			} catch (RuntimeException exception) {
				LuxSmpCore.LOGGER.error("Menu action failed in {}", this.getClass().getSimpleName(), exception);
				this.player.sendSystemMessage(Text.red("That action could not be completed. Nothing was charged."));
			}
			playClick();
		}
		resync();
	}

	protected abstract void onClick(int slot, int button, boolean shift);

	protected final void resync() {
		this.setCarried(ItemStack.EMPTY);
		this.sendAllDataToRemote();
	}

	protected final void playClick() {
		if (LuxSmpCore.config == null || !LuxSmpCore.config.general.playSounds) {
			return;
		}
		this.player.level().playSound(null, this.player.getX(), this.player.getY(), this.player.getZ(),
				SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6f, 1.1f);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		return ItemStack.EMPTY;
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		this.setCarried(ItemStack.EMPTY);
	}

	protected final void set(int slot, ItemStack stack) {
		if (slot >= 0 && slot < this.container.getContainerSize()) {
			this.container.setItem(slot, stack);
		}
	}

	protected final void label(int slot, String icon, Component name, Component... lore) {
		set(slot, ItemStacks.display(icon, name, ItemStacks.lore(lore)));
	}

	protected final ItemStack filler() {
		ItemStack stack = new ItemStack(Items.STAINED_GLASS_PANE.pick(DyeColor.GRAY));
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(" ").withStyle(ChatFormatting.DARK_GRAY));
		return stack;
	}

	protected final Component title(String value) {
		return Component.literal(value).withStyle(ChatFormatting.GOLD);
	}

	protected static ItemStack named(ItemStack stack, Component name, List<Component> lore) {
		stack.set(DataComponents.CUSTOM_NAME, name);
		if (lore != null && !lore.isEmpty()) {
			stack.set(DataComponents.LORE, new ItemLore(List.copyOf(lore)));
		}
		return stack;
	}

	protected final void backButton(int slot) {
		label(slot, "minecraft:arrow", Text.white("Back").withStyle(ChatFormatting.GOLD),
				Text.gray("Return to the previous screen"));
	}

	protected final void mainMenuButton(int slot) {
		label(slot, "minecraft:compass", Text.gold("Main Menu"), Text.gray("Return to /lux"));
	}
}
