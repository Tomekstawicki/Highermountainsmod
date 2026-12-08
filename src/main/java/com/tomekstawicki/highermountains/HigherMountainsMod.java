package com.tomekstawicki.highermountains;

import com.tomekstawicki.highermountains.command.RangeCommands;
import com.tomekstawicki.highermountains.config.ConfigManager;
import com.tomekstawicki.highermountains.config.HigherMountainsConfig;
import com.tomekstawicki.highermountains.worldgen.ModWorldgen;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Glowny punkt wejscia moda.
 *
 * Etap 2: tylko ladowanie konfiguracji. Biomy, wysokosc swiata i pasma gorskie
 * zostana dodane w kolejnych etapach.
 */
public class HigherMountainsMod implements ModInitializer {

	public static final String MOD_ID = "highermountains";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static HigherMountainsConfig config = new HigherMountainsConfig();

	/** Aktualna konfiguracja (zawsze poprawna, po walidacji). */
	public static HigherMountainsConfig config() {
		return config;
	}

	@Override
	public void onInitialize() {
		config = ConfigManager.load(LOGGER);
		ModWorldgen.register();
		RangeCommands.register();
		com.tomekstawicki.highermountains.command.LocatorCompass.register();
		LOGGER.info("Higher Mountains zaladowany.");
	}
}
