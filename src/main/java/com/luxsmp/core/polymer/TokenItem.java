package com.luxsmp.core.polymer;

import com.luxsmp.core.LuxSmpCore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Single-use token (repair, teleport, machine upgrade). */
public final class TokenItem extends LuxPolymerItem {
	private final String tokenId;

	public TokenItem(String tokenId, Item.Properties properties, Item vanillaItem) {
		super(properties, vanillaItem, tokenId);
		this.tokenId = tokenId;
	}

	public String tokenId() {
		return this.tokenId;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (LuxSmpCore.consumables == null) {
			return InteractionResult.FAIL;
		}
		return LuxSmpCore.consumables.useToken(serverPlayer, this.tokenId, hand);
	}
}
