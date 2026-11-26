package com.luxsmp.core.duel;

import java.util.Locale;

/** Lifecycle of a duel. A duel only becomes ACTIVE once both wagers are fully reserved. */
public enum DuelState {
	PENDING,
	ACCEPTED,
	COUNTDOWN,
	ACTIVE,
	FINISHED,
	CANCELLED;

	public static DuelState parse(String value) {
		if (value == null || value.isBlank()) {
			return PENDING;
		}
		String normalised = value.trim().toUpperCase(Locale.ROOT);
		for (DuelState state : values()) {
			if (state.name().equals(normalised)) {
				return state;
			}
		}
		return PENDING;
	}

	public boolean inProgress() {
		return this == PENDING || this == ACCEPTED || this == COUNTDOWN || this == ACTIVE;
	}
}
