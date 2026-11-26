package com.luxsmp.core.week;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.util.Text;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The single place that decides whether EconomyCraft's server shop may open.
 *
 * <p>Farming Week opens the shop; PvP Week closes it with its own wording so players know it
 * comes back next week. Every entry point — /shop, /shop search and EconomyCraft's own Shop
 * button inside /eco — asks this class, so there is no way around the gate.</p>
 */
public final class ShopGate {
	public static final String PVP_CLOSED =
			"The server shop is closed during PvP Week. Come back next week.";
	public static final String OUTSIDE_FARMING =
			"The server shop is only open during Farming Week.";

	private ShopGate() {
	}

	/** @return true when the shop is closed; the player has already been told why. */
	public static boolean blocked(ServerPlayer player) {
		Component message = message();
		if (message == null) {
			return false;
		}
		player.sendSystemMessage(message);
		return true;
	}

	/** @return true when the shop is closed; the source has already been told why. */
	public static boolean blocked(CommandSourceStack source) {
		Component message = message();
		if (message == null) {
			return false;
		}
		source.sendSystemMessage(message);
		return true;
	}

	public static boolean open() {
		return message() == null;
	}

	/** @return the refusal, or null while the shop is allowed to open. */
	public static Component message() {
		if (LuxSmpCore.week == null || LuxSmpCore.week.farmingActive()) {
			return null;
		}
		return Text.red(LuxSmpCore.week.pvpActive() ? PVP_CLOSED : OUTSIDE_FARMING);
	}
}
