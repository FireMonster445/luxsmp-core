package com.luxsmp.core.gui;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.CosmeticsConfig.CosmeticConfig;
import com.luxsmp.core.player.PlayerData;
import com.luxsmp.core.util.ItemStacks;
import com.luxsmp.core.util.Text;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;

/** Cosmetics collection: tabs per type, equip/unequip, unlock and preview. */
public final class CosmeticsMenu extends LuxMenu {
	private static final String[] TYPES = {"PARTICLE", "TITLE", "JOIN_EFFECT", "KILL_EFFECT", "VICTORY_EFFECT"};
	private static final int[] TAB_SLOTS = {0, 1, 2, 3, 4};
	private static final int BACK = 49;
	private static final int MAIN = 53;

	private final String type;

	private CosmeticsMenu(int syncId, ServerPlayer player, String type) {
		super(syncId, player, 6);
		this.type = type;
		refresh();
	}

	public static void open(ServerPlayer player) {
		open(player, "PARTICLE");
	}

	public static void open(ServerPlayer player, String type) {
		Menus.open(player, Component.literal("Cosmetics").withStyle(ChatFormatting.GOLD),
				6, (syncId, p, rows) -> new CosmeticsMenu(syncId, p, type));
	}

	@Override
	protected void build() {
		for (int i = 0; i < TYPES.length; i++) {
			String tab = TYPES[i];
			boolean selected = tab.equalsIgnoreCase(this.type);
			label(TAB_SLOTS[i], selected ? "minecraft:lime_stained_glass_pane" : "minecraft:gray_stained_glass_pane",
					Text.gold(prettify(tab)),
					Text.gray(selected ? "Showing this category" : "Click to show this category"));
		}
		PlayerData data = LuxSmpCore.data.player(this.player.getUUID().toString(),
				this.player.getGameProfile().name());
		List<CosmeticConfig> cosmetics = LuxSmpCore.cosmetics == null
				? List.of() : LuxSmpCore.cosmetics.byType(this.type);
		String equipped = data.equipped.get(this.type);
		int slot = 9;
		for (CosmeticConfig cosmetic : cosmetics) {
			if (slot >= 45) {
				break;
			}
			boolean owned = data.ownsCosmetic(cosmetic.id);
			boolean active = cosmetic.id.equals(equipped);
			ItemStack icon = ItemStacks.stack(cosmetic.icon, 1);
			Long expiry = data.cosmeticExpiry.get(cosmetic.id);
			String expiryLine = expiry != null && expiry > 0L
					? "Expires in " + Text.formatDuration(expiry - System.currentTimeMillis())
					: "Permanent";
			named(icon, Text.legacy(rarityColor(cosmetic.rarity) + cosmetic.displayName), List.of(
					Text.gray(cosmetic.type),
					Text.gray(cosmetic.description == null || cosmetic.description.isBlank()
							? "A LuxSMP cosmetic" : cosmetic.description),
					owned ? Text.green(expiryLine) : Text.gray("Price: ").copy().append(Text.green(
							LuxSmpCore.economy == null ? String.valueOf(cosmetic.price)
									: LuxSmpCore.economy.format(cosmetic.price))),
					owned ? (active ? Text.gold("Equipped") : Text.yellow("Click to equip"))
							: Text.yellow("Click to unlock"),
					Text.darkGray("Right-click to preview")));
			set(slot++, icon);
		}
		if (cosmetics.isEmpty()) {
			label(22, "minecraft:barrier", Text.gray("No cosmetics configured in this category"));
		}
		backButton(BACK);
		mainMenuButton(MAIN);
	}

	@Override
	protected void onClick(int slot, int button, boolean shift) {
		if (slot == BACK || slot == MAIN) {
			MainMenu.open(this.player);
			return;
		}
		for (int i = 0; i < TAB_SLOTS.length; i++) {
			if (TAB_SLOTS[i] == slot) {
				open(this.player, TYPES[i]);
				return;
			}
		}
		if (slot < 9 || slot >= 45) {
			return;
		}
		List<CosmeticConfig> cosmetics = LuxSmpCore.cosmetics == null
				? List.of() : LuxSmpCore.cosmetics.byType(this.type);
		int index = slot - 9;
		if (index < 0 || index >= cosmetics.size()) {
			return;
		}
		CosmeticConfig cosmetic = cosmetics.get(index);
		PlayerData data = LuxSmpCore.data.player(this.player.getUUID().toString(),
				this.player.getGameProfile().name());
		boolean owned = data.ownsCosmetic(cosmetic.id);
		if (!owned) {
			if (button == 1) {
				LuxSmpCore.cosmetics.preview(this.player, cosmetic.id);
				return;
			}
			buy(cosmetic);
			return;
		}
		if (button == 1) {
			LuxSmpCore.cosmetics.preview(this.player, cosmetic.id);
			return;
		}
		String equipped = data.equipped.get(this.type);
		if (cosmetic.id.equals(equipped)) {
			LuxSmpCore.cosmetics.unequip(this.player, this.type);
		} else {
			LuxSmpCore.cosmetics.equip(this.player, cosmetic.id);
		}
		refresh();
	}

	private void buy(CosmeticConfig cosmetic) {
		if (LuxSmpCore.economy == null || !LuxSmpCore.economy.available()) {
			this.player.sendSystemMessage(Text.red("The economy is unavailable right now."));
			return;
		}
		if (!LuxSmpCore.economy.charge(this.player.getUUID(), cosmetic.price, "cosmetic_purchase")) {
			this.player.sendSystemMessage(Text.red("You cannot afford that cosmetic ("
					+ LuxSmpCore.economy.format(cosmetic.price) + ")."));
			return;
		}
		if (!LuxSmpCore.cosmetics.unlock(this.player, cosmetic.id, "purchase")) {
			LuxSmpCore.economy.refund(this.player.getUUID(), cosmetic.price, "cosmetic_refund");
			this.player.sendSystemMessage(Text.red("That cosmetic could not be unlocked. Your money was refunded."));
			return;
		}
		LuxSmpCore.cosmetics.equip(this.player, cosmetic.id);
		refresh();
	}

	private static String prettify(String type) {
		String lower = type.toLowerCase(Locale.ROOT).replace('_', ' ');
		StringBuilder builder = new StringBuilder();
		for (String part : lower.split(" ")) {
			if (part.isEmpty()) {
				continue;
			}
			if (!builder.isEmpty()) {
				builder.append(' ');
			}
			builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return builder.toString();
	}

	private static String rarityColor(String rarity) {
		return switch (rarity == null ? "COMMON" : rarity.toUpperCase(Locale.ROOT)) {
			case "RARE" -> "&b";
			case "LEGENDARY" -> "&6";
			case "EPIC" -> "&5";
			default -> "&f";
		};
	}
}
