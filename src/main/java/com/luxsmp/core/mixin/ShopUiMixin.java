package com.luxsmp.core.mixin;

import com.luxsmp.core.week.ShopGate;
import com.reazip.economycraft.EconomyManager;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Closes EconomyCraft's shop screens themselves, not just the /shop command.
 *
 * <p>EconomyCraft's /eco hub has its own Shop button that opens {@code ShopUi} without going
 * through a command, so the command gate alone would leave that door open. This mixin lives in
 * its own optional configuration: EconomyCraft is only suggested, and a missing target must not
 * stop the server from booting.</p>
 */
@Mixin(targets = "com.reazip.economycraft.shop.ShopUi")
public abstract class ShopUiMixin {
	@Inject(method = "open(Lnet/minecraft/server/level/ServerPlayer;Lcom/reazip/economycraft/EconomyManager;)V",
			at = @At("HEAD"), cancellable = true, require = 1)
	private static void luxsmp$closeShop(ServerPlayer player, EconomyManager economy,
			CallbackInfo info) {
		if (ShopGate.blocked(player)) {
			info.cancel();
		}
	}

	@Inject(method = "open(Lnet/minecraft/server/level/ServerPlayer;Lcom/reazip/economycraft/EconomyManager;Ljava/lang/String;)V",
			at = @At("HEAD"), cancellable = true, require = 1)
	private static void luxsmp$closeShopCategory(ServerPlayer player, EconomyManager economy,
			String category, CallbackInfo info) {
		if (ShopGate.blocked(player)) {
			info.cancel();
		}
	}

	@Inject(method = "openSearch(Lnet/minecraft/server/level/ServerPlayer;Lcom/reazip/economycraft/EconomyManager;Ljava/lang/String;)V",
			at = @At("HEAD"), cancellable = true, require = 1)
	private static void luxsmp$closeShopSearch(ServerPlayer player, EconomyManager economy,
			String query, CallbackInfo info) {
		if (ShopGate.blocked(player)) {
			info.cancel();
		}
	}
}
