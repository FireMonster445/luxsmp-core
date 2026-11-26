package com.luxsmp.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Loads the nine JSON configuration files from {@code config/luxsmp-core/}.
 * Missing files are written with defaults; malformed files are backed up and replaced
 * by defaults so a broken config can never prevent the server from starting.
 */
public final class LuxConfig {
	private static final Gson GSON = new GsonBuilder()
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	public GeneralConfig general = new GeneralConfig();
	public MachinesConfig machines = new MachinesConfig();
	public EconomyConfig economy = new EconomyConfig();
	public MarketConfig market = new MarketConfig();
	public BoostsConfig boosts = new BoostsConfig();
	public ConsumablesConfig consumables = new ConsumablesConfig();
	public CosmeticsConfig cosmetics = new CosmeticsConfig();
	public LootBoxesConfig lootboxes = new LootBoxesConfig();
	public WeeklyConfig weekly = new WeeklyConfig();

	private transient Path directory;

	private LuxConfig() {
	}

	public static LuxConfig load(Path directory, Logger logger) {
		LuxConfig config = new LuxConfig();
		config.directory = directory;
		try {
			Files.createDirectories(directory);
		} catch (IOException exception) {
			logger.error("Could not create LuxSMP config directory {}", directory, exception);
			return config;
		}
		config.general = read(directory.resolve("general.json"), GeneralConfig.class, new GeneralConfig(), logger);
		config.machines = read(directory.resolve("machines.json"), MachinesConfig.class, Defaults.machines(), logger);
		config.economy = read(directory.resolve("economy.json"), EconomyConfig.class, new EconomyConfig(), logger);
		config.market = read(directory.resolve("market.json"), MarketConfig.class, Defaults.market(), logger);
		config.boosts = read(directory.resolve("boosts.json"), BoostsConfig.class, Defaults.boosts(), logger);
		config.consumables = read(directory.resolve("consumables.json"), ConsumablesConfig.class, Defaults.consumables(), logger);
		config.cosmetics = read(directory.resolve("cosmetics.json"), CosmeticsConfig.class, Defaults.cosmetics(), logger);
		config.lootboxes = read(directory.resolve("lootboxes.json"), LootBoxesConfig.class, Defaults.lootboxes(), logger);
		config.weekly = read(directory.resolve("weekly.json"), WeeklyConfig.class, Defaults.weekly(), logger);
		return config;
	}

	/** Forces every file to be rewritten from the current in-memory values. */
	public void saveAll(Logger logger) {
		if (this.directory == null) {
			return;
		}
		write(this.directory.resolve("general.json"), this.general, logger);
		write(this.directory.resolve("machines.json"), this.machines, logger);
		write(this.directory.resolve("economy.json"), this.economy, logger);
		write(this.directory.resolve("market.json"), this.market, logger);
		write(this.directory.resolve("boosts.json"), this.boosts, logger);
		write(this.directory.resolve("consumables.json"), this.consumables, logger);
		write(this.directory.resolve("cosmetics.json"), this.cosmetics, logger);
		write(this.directory.resolve("lootboxes.json"), this.lootboxes, logger);
		write(this.directory.resolve("weekly.json"), this.weekly, logger);
	}

	public List<String> validate() {
		List<String> problems = new ArrayList<>();
		problems.addAll(this.general.validate());
		problems.addAll(this.machines.validate());
		problems.addAll(this.economy.validate());
		problems.addAll(this.market.validate());
		problems.addAll(this.boosts.validate());
		problems.addAll(this.consumables.validate());
		problems.addAll(this.cosmetics.validate());
		problems.addAll(this.lootboxes.validate());
		problems.addAll(this.weekly.validate());
		return problems;
	}

	private static <T> T read(Path path, Class<T> type, T defaults, Logger logger) {
		if (!Files.exists(path)) {
			write(path, defaults, logger);
			return defaults;
		}
		try {
			String json = Files.readString(path, StandardCharsets.UTF_8);
			JsonElement parsed = JsonParser.parseString(json);
			if (!parsed.isJsonObject()) {
				throw new JsonSyntaxException("file contained no JSON object");
			}
			JsonObject object = parsed.getAsJsonObject();
			if (type == MachinesConfig.class) {
				migrateMachineRates(object);
			}
			T loaded = GSON.fromJson(object, type);
			if (loaded == null) {
				throw new JsonSyntaxException("file contained no JSON object");
			}
			return loaded;
		} catch (IOException | JsonSyntaxException exception) {
			logger.error("Invalid LuxSMP config at {} - backing it up and using defaults", path, exception);
			backup(path, logger);
			write(path, defaults, logger);
			return defaults;
		}
	}

	/** Converts pre-1.1 per-hour machine rates to per-minute rates without changing throughput. */
	private static void migrateMachineRates(JsonObject root) {
		JsonElement typesElement = root.get("types");
		if (typesElement == null || !typesElement.isJsonObject()) {
			return;
		}
		for (Map.Entry<String, JsonElement> typeEntry : typesElement.getAsJsonObject().entrySet()) {
			if (!typeEntry.getValue().isJsonObject()) {
				continue;
			}
			JsonElement levelsElement = typeEntry.getValue().getAsJsonObject().get("levels");
			if (levelsElement == null || !levelsElement.isJsonArray()) {
				continue;
			}
			for (JsonElement levelElement : levelsElement.getAsJsonArray()) {
				if (!levelElement.isJsonObject()) {
					continue;
				}
				JsonObject level = levelElement.getAsJsonObject();
				if (!level.has("ratePerMinute") && level.has("ratePerHour")) {
					try {
						level.addProperty("ratePerMinute", level.get("ratePerHour").getAsDouble() / 60.0);
					} catch (RuntimeException ignored) {
						// Leave the default rate in place; validation will report the bad value.
					}
				}
				level.remove("ratePerHour");
			}
		}
	}

	private static void write(Path path, Object value, Logger logger) {
		try {
			Files.createDirectories(path.getParent());
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			Files.writeString(temp, GSON.toJson(value), StandardCharsets.UTF_8);
			try {
				Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (IOException atomicFailure) {
				Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException exception) {
			logger.error("Could not write LuxSMP config {}", path, exception);
		}
	}

	private static void backup(Path path, Logger logger) {
		try {
			Path backup = path.resolveSibling(path.getFileName() + ".broken-" + Instant.now().toEpochMilli());
			Files.move(path, backup, StandardCopyOption.REPLACE_EXISTING);
			logger.warn("Backed up broken config to {}", backup.getFileName());
		} catch (IOException exception) {
			logger.warn("Could not back up broken config {}", path, exception);
		}
	}
}
