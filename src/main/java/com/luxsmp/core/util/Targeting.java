package com.luxsmp.core.util;

import com.luxsmp.core.LuxSmpCore;
import com.luxsmp.core.machine.Machine;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Optional;

/** Finds the block or machine a player is looking at. */
public final class Targeting {
	private Targeting() {
	}

	public static Optional<BlockHitResult> block(ServerPlayer player, double distance) {
		HitResult hit = player.pick(distance, 0.0f, false);
		if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
			return Optional.of(blockHit);
		}
		return Optional.empty();
	}

	public static Optional<Machine> machine(ServerPlayer player, double distance) {
		if (LuxSmpCore.machines == null) {
			return Optional.empty();
		}
		return block(player, distance).flatMap(hit ->
				LuxSmpCore.machines.at(player.level().dimension(), hit.getBlockPos()));
	}
}
