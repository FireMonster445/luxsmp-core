package com.luxsmp.core.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

/** Opens LuxSMP screens as ordinary vanilla chest menus. */
public final class Menus {
	private Menus() {
	}

	@FunctionalInterface
	public interface Factory {
		LuxMenu create(int syncId, ServerPlayer player, int rows);
	}

	public static void open(ServerPlayer player, Component title, int rows, Factory factory) {
		player.openMenu(new SimpleMenuProvider((syncId, inventory, p) -> factory.create(syncId, player, rows), title));
	}
}
