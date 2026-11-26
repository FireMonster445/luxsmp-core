package com.luxsmp.core.polymer;

import com.luxsmp.core.machine.MachineType;
import eu.pb4.polymer.core.api.block.PolymerBlock;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A server-side machine block. The server always uses the real LuxSMP block; clients are
 * sent a Polymer block state that maps to the model in the generated resource pack, with a
 * vanilla fallback when Polymer has no model available.
 */
public final class MachineBlock extends Block implements PolymerBlock {
	private final MachineType type;
	private final BlockState fallbackState;
	private BlockState polymerState;

	public MachineBlock(MachineType type, ResourceKey<Block> id, BlockState fallbackState) {
		super(BlockBehaviour.Properties.of()
				.setId(id)
				.strength(4.5f, 1200.0f)
				.sound(SoundType.METAL)
				.requiresCorrectToolForDrops()
				.noLootTable());
		this.type = type;
		this.fallbackState = fallbackState;
	}

	public MachineType type() {
		return this.type;
	}

	public void setPolymerState(BlockState polymerState) {
		this.polymerState = polymerState;
	}

	public BlockState clientState() {
		return this.polymerState != null ? this.polymerState : this.fallbackState;
	}

	@Override
	public BlockState getPolymerBlockState(BlockState state, PacketContext context) {
		return clientState();
	}
}
