package com.luxsmp.core.machine;

import java.util.Locale;

/** The four machine families. Config keys and registry names are derived from these names. */
public enum MachineType {
	WOODCUTTER("barrel", "minecraft:barrel"),
	QUARRY("stonecutter", "minecraft:stonecutter"),
	GREENHOUSE("moss_block", "minecraft:moss_block"),
	MOB_COLLECTOR("spawner", "minecraft:spawner");

	private final String fallbackModel;
	private final String fallbackBlock;

	MachineType(String fallbackModel, String fallbackBlock) {
		this.fallbackModel = fallbackModel;
		this.fallbackBlock = fallbackBlock;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public String fallbackModel() {
		return this.fallbackModel;
	}

	public String fallbackBlockId() {
		return this.fallbackBlock;
	}

	public String displayName() {
		return switch (this) {
			case WOODCUTTER -> "Woodcutter";
			case QUARRY -> "Quarry";
			case GREENHOUSE -> "Greenhouse";
			case MOB_COLLECTOR -> "Mob Collector";
		};
	}

	public static MachineType parse(String value) {
		if (value == null) {
			return null;
		}
		for (MachineType type : values()) {
			if (type.name().equalsIgnoreCase(value) || type.id().equalsIgnoreCase(value)) {
				return type;
			}
		}
		return null;
	}
}
