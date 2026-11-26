package com.luxsmp.core.mixin;

import com.luxsmp.core.week.ShopGate;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Refuses EconomyCraft's {@code /shop} command (and {@code /shop search}) unless Farming Week
 * is active. Everything that runs a command string goes through
 * {@code Commands#performCommand}: chat, command blocks and our own menu button.
 */
@Mixin(Commands.class)
public abstract class ShopCommandMixin {
	@Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
	private void luxsmp$closeServerShop(ParseResults<CommandSourceStack> parse, String command,
			CallbackInfo info) {
		if (!isShopCommand(parse)) {
			return;
		}
		if (ShopGate.blocked(parse.getContext().getSource())) {
			info.cancel();
		}
	}

	private static boolean isShopCommand(ParseResults<CommandSourceStack> parse) {
		if (parse == null) {
			return false;
		}
		var nodes = parse.getContext().getNodes();
		if (nodes.isEmpty()) {
			return false;
		}
		return "shop".equals(nodes.get(0).getNode().getName());
	}
}
