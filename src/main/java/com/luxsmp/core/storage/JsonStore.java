package com.luxsmp.core.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

/**
 * A single JSON data file with atomic writes. Load is done on the server thread once at
 * startup; saves happen on the shared data executor.
 */
public final class JsonStore<T> {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path path;
	private final Class<T> type;
	private final Logger logger;
	private T value;

	public JsonStore(Path path, Class<T> type, T fallback, Logger logger) {
		this.path = path;
		this.type = type;
		this.logger = logger;
		this.value = fallback;
	}

	public void load() {
		if (!Files.exists(this.path)) {
			return;
		}
		try {
			String json = Files.readString(this.path, StandardCharsets.UTF_8);
			T loaded = GSON.fromJson(json, this.type);
			if (loaded == null) {
				throw new JsonSyntaxException("empty data file");
			}
			this.value = loaded;
		} catch (IOException | RuntimeException exception) {
			this.logger.error("Could not read {} - starting from an empty data set. The broken file was kept as a backup.",
					this.path, exception);
			try {
				Path backup = this.path.resolveSibling(this.path.getFileName() + ".broken-" + Instant.now().toEpochMilli());
				Files.copy(this.path, backup, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException backupFailure) {
				this.logger.warn("Could not back up {}", this.path, backupFailure);
			}
		}
	}

	public T get() {
		return this.value;
	}

	public void set(T value) {
		this.value = value;
	}

	public Path path() {
		return this.path;
	}

	/** Writes synchronously; call from the data executor or on shutdown. */
	public void save() {
		try {
			Files.createDirectories(this.path.getParent());
			Path temp = this.path.resolveSibling(this.path.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(this.value), StandardCharsets.UTF_8);
			try {
				Files.move(temp, this.path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicFailure) {
				Files.move(temp, this.path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException exception) {
			this.logger.error("Could not save LuxSMP data to {}", this.path, exception);
		}
	}
}
