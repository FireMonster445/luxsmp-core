package com.luxsmp.core.polymer;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.config.LootBoxesConfig;
import com.luxsmp.core.util.Text;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Placeable crate block item. Opening happens by right-clicking the placed crate. */
public final class CrateItem extends LuxPolymerItem {
	private final String crateId;

	public CrateItem(String crateId, Item.Properties properties, Item vanillaItem) {
		super(properties, vanillaItem, "crate_" + crateId.toLowerCase(java.util.Locale.ROOT));
		this.crateId = crateId;
	}

	public String crateId() {
		return this.crateId;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		ServerPlayer player = context.getPlayer() instanceof ServerPlayer serverPlayer ? serverPlayer : null;
		if (player == null) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (LuxSmpCore.lootBoxes == null) {
			return InteractionResult.FAIL;
		}
		BlockPos target = context.getClickedPos().relative(context.getClickedFace());
		if (!level.getBlockState(target).canBeReplaced()
				|| level.getBlockState(target).getBlock() instanceof CrateBlock) {
			return InteractionResult.FAIL;
		}
		CrateBlock block = ModRegistry.crateBlock(this.crateId);
		if (block == null || !level.setBlockAndUpdate(target, block.defaultBlockState())) {
			return InteractionResult.FAIL;
		}
		if (!player.isCreative()) {
			context.getItemInHand().shrink(1);
		}
		LootBoxesConfig.CrateConfig crate = LuxSmpCore.lootBoxes.crate(this.crateId);
		String name = crate == null ? "crate" : crate.displayName;
		player.sendSystemMessage(Text.green("Placed " + name + ". Right-click it to roll."));
		return InteractionResult.SUCCESS;
	}
}
