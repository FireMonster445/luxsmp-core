package com.luxsmp.core.polymer;

import eu.pb4.polymer.core.api.block.PolymerBlock;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A placeable crate block. The server uses the real LuxSMP block; vanilla clients see the
 * Polymer model from the generated resource pack, or the configured fallback state.
 */
public final class CrateBlock extends Block implements PolymerBlock {
	private final String crateId;
	private final BlockState fallbackState;
	private BlockState polymerState;

	public CrateBlock(String crateId, ResourceKey<Block> id, BlockState fallbackState) {
		super(BlockBehaviour.Properties.of()
				.setId(id)
				.strength(2.5f, 600.0f)
				.sound(SoundType.WOOD)
				.noLootTable());
		this.crateId = crateId;
		this.fallbackState = fallbackState;
	}

	public String crateId() {
		return this.crateId;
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
