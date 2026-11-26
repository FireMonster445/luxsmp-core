package com.luxsmp.core.mixin;

import com.luxsmp.core.week.BountyTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Keeps the invisible armour stand that carries a bounty label out of every crosshair pick.
 *
 * <p>The stand follows its player and so sits inside the player's own hitbox, where it would
 * otherwise be the nearest thing under the crosshair and eat that player's attack or
 * right-click. Reporting it as not pickable means clicks and attacks pass straight through to
 * the player behind it, exactly as if the label were not there at all.</p>
 */
@Mixin(Entity.class)
public abstract class BountyLabelPickMixin {
	@Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
	private void luxsmp$skipBountyLabel(CallbackInfoReturnable<Boolean> info) {
		Entity self = (Entity) (Object) this;
		if (self instanceof ArmorStand && self.entityTags().contains(BountyTags.TAG)) {
			info.setReturnValue(false);
		}
	}
}
