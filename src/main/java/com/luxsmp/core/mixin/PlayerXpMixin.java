package com.luxsmp.core.mixin;

import com.luxsmp.core.LuxSmpCore;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Applies the LuxSMP XP boost to every vanilla experience source that funnels through
 * {@code Player#giveExperiencePoints}: mining ores, smelting, mob kills, fishing, trading
 * and experience bottles. Amounts are never reduced and never become negative.
 */
@Mixin(Player.class)
public abstract class PlayerXpMixin {
	@ModifyVariable(method = "giveExperiencePoints", at = @At("HEAD"), argsOnly = true)
	private int luxsmp$applyXpBoost(int amount) {
		if (amount <= 0 || LuxSmpCore.boosts == null) {
			return amount;
		}
		Player self = (Player) (Object) this;
		double multiplier = LuxSmpCore.boosts.xpMultiplier(self);
		if (multiplier <= 1.0) {
			return amount;
		}
		long boosted = Math.round(amount * multiplier);
		if (boosted > Integer.MAX_VALUE) {
			return Integer.MAX_VALUE;
		}
		return (int) Math.max(amount, boosted);
	}
}
