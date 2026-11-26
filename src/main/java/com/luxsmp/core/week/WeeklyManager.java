package com.luxsmp.core.week;

import com.luxsmp.core.storage.DataManager;
import com.luxsmp.core.storage.Stores;
import com.luxsmp.core.util.Text;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

/**
 * Holds the single active weekly game mode. Administrators switch it explicitly; there is no
 * automatic scheduling. The choice is written to disk synchronously before the new mode is
 * announced, so a restart always comes back with the mode the server actually ran.
 */
public final class WeeklyManager {
	private final DataManager data;
	private final Logger logger;
	private WeeklyMode mode = WeeklyMode.NONE;
	private long activatedAt;
	private String activatedBy = "";

	public WeeklyManager(DataManager data, Logger logger) {
		this.data = data;
		this.logger = logger;
	}

	/** Reads the persisted mode after {@link DataManager#init}. */
	public void load() {
		Stores.WeekStore store = this.data.week();
		this.mode = WeeklyMode.parse(store.activeMode);
		this.activatedAt = store.activatedAt;
		this.activatedBy = store.activatedBy == null ? "" : store.activatedBy;
		if (this.mode != WeeklyMode.NONE) {
			this.logger.info("Weekly mode restored: {} (activated by {})", this.mode.displayName(),
					this.activatedBy.isBlank() ? "unknown" : this.activatedBy);
		}
		store.activeMode = this.mode.id().toUpperCase(java.util.Locale.ROOT);
		store.activatedAt = this.activatedAt;
		store.activatedBy = this.activatedBy;
	}

	public WeeklyMode mode() {
		return this.mode;
	}

	public boolean farmingActive() {
		return this.mode.farming();
	}

	public boolean pvpActive() {
		return this.mode.pvp();
	}

	public boolean active() {
		return this.mode != WeeklyMode.NONE;
	}

	public long activatedAt() {
		return this.activatedAt;
	}

	/** @return true when the mode changed. */
	public synchronized boolean activate(WeeklyMode next, String actor) {
		if (next == null || next == WeeklyMode.NONE) {
			return stop(actor);
		}
		WeeklyMode previous = this.mode;
		this.mode = next;
		this.activatedAt = System.currentTimeMillis();
		this.activatedBy = actor == null ? "" : actor;
		store();
		this.data.flushBlocking();
		this.logger.info("Weekly mode switched from {} to {} by {}", previous.displayName(),
				next.displayName(), this.activatedBy.isBlank() ? "console" : this.activatedBy);
		return true;
	}

	/** @return true when a mode was actually stopped. */
	public synchronized boolean stop(String actor) {
		WeeklyMode previous = this.mode;
		if (previous == WeeklyMode.NONE) {
			return false;
		}
		this.mode = WeeklyMode.NONE;
		this.activatedAt = 0L;
		this.activatedBy = actor == null ? "" : actor;
		store();
		this.data.flushBlocking();
		this.logger.info("Weekly mode {} stopped by {}", previous.displayName(),
				this.activatedBy.isBlank() ? "console" : this.activatedBy);
		return true;
	}

	private void store() {
		Stores.WeekStore store = this.data.week();
		store.activeMode = this.mode.id().toUpperCase(java.util.Locale.ROOT);
		store.activatedAt = this.activatedAt;
		store.activatedBy = this.activatedBy;
		this.data.markDirty();
	}

	public Component statusComponent() {
		if (!active()) {
			return Text.gold("Weekly mode: ").copy().append(Text.white("none"))
					.copy().append(Text.gray(" — activate one with /lux admin week farming|pvp"));
		}
		return Text.gold("Weekly mode: ").copy().append(Text.white(this.mode.displayName()))
				.copy().append(Text.gray(" — " + this.mode.description()));
	}
}
