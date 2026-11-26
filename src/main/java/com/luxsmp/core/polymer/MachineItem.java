package com.luxsmp.core.polymer;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.machine.Machine;
import com.luxsmp.core.machine.MachineType;
import com.luxsmp.core.util.Text;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Purchased machine item. Using it on a block places the machine and registers ownership. */
public final class MachineItem extends LuxPolymerItem {
	private final MachineType type;

	public MachineItem(MachineType type, Item.Properties properties, Item vanillaItem) {
		super(properties, vanillaItem, type.id());
		this.type = type;
	}

	public MachineType type() {
		return this.type;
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
		if (LuxSmpCore.machines == null || LuxSmpCore.config == null) {
			return InteractionResult.FAIL;
		}
		BlockPos target = context.getClickedPos().relative(context.getClickedFace());
		if (!level.getBlockState(target).canBeReplaced()) {
			return InteractionResult.FAIL;
		}
		if (level.getBlockState(target).getBlock() instanceof MachineBlock) {
			return InteractionResult.FAIL;
		}
		if (LuxSmpCore.machines.countOwned(player.getUUID()) >= LuxSmpCore.config.machines.maxMachinesPerPlayer) {
			player.sendSystemMessage(Text.red("You have reached your machine limit ("
					+ LuxSmpCore.config.machines.maxMachinesPerPlayer + ")."));
			return InteractionResult.FAIL;
		}
		BlockState state = ModRegistry.machineBlock(this.type).defaultBlockState();
		if (!level.setBlockAndUpdate(target, state)) {
			return InteractionResult.FAIL;
		}
		Machine machine = LuxSmpCore.machines.create(this.type, player.getUUID(),
				((ServerLevel) level).dimension(), target);
		if (machine == null) {
			level.removeBlock(target, false);
			player.sendSystemMessage(Text.red("Another machine already occupies that block."));
			return InteractionResult.FAIL;
		}
		if (!player.isCreative()) {
			context.getItemInHand().shrink(1);
		}
		player.sendSystemMessage(Text.green("Placed " + this.type.displayName() + ". Right-click it to manage it."));
		return InteractionResult.SUCCESS;
	}
}
