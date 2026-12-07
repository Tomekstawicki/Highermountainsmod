package com.tomekstawicki.highermountains.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Wczytuje i zapisuje plik konfiguracji (config/highermountains.json).
 *
 * Zasady bezpieczenstwa:
 * - brak pliku: tworzymy go z wartosciami domyslnymi;
 * - uszkodzony plik: nie nadpisujemy go, uzywamy wartosci domyslnych i piszemy ostrzezenie w logu;
 * - bledne wartosci: sa naprawiane przez {@link HigherMountainsConfig#sanitize()}.
 */
public final class ConfigManager {

	private static final String FILE_NAME = "highermountains.json";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private ConfigManager() {
	}

	public static HigherMountainsConfig load(Logger logger) {
		Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);

		if (!Files.exists(path)) {
			HigherMountainsConfig defaults = new HigherMountainsConfig();
			save(path, defaults, logger);
			return defaults;
		}

		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			HigherMountainsConfig loaded = GSON.fromJson(reader, HigherMountainsConfig.class);
			if (loaded == null) {
				logger.warn("Plik {} jest pusty. Uzywam wartosci domyslnych.", FILE_NAME);
				return new HigherMountainsConfig();
			}
			if (loaded.sanitize()) {
				logger.warn("Niektore wartosci w {} byly poza dozwolonym zakresem i zostaly poprawione (plik nie zostal zmieniony).", FILE_NAME);
			}
			return loaded;
		} catch (Exception e) {
			logger.warn("Nie udalo sie wczytac {} ({}). Uzywam wartosci domyslnych.", FILE_NAME, e.getMessage());
			return new HigherMountainsConfig();
		}
	}

	private static void save(Path path, HigherMountainsConfig config, Logger logger) {
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(config, writer);
			}
		} catch (IOException e) {
			logger.warn("Nie udalo sie zapisac {}: {}", FILE_NAME, e.getMessage());
		}
	}
}
