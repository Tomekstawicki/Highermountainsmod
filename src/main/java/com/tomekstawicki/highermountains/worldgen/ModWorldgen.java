package com.tomekstawicki.highermountains.worldgen;

import com.tomekstawicki.highermountains.HigherMountainsMod;
import com.tomekstawicki.highermountains.worldgen.biome.RangeBiomeSource;
import com.tomekstawicki.highermountains.worldgen.density.RangeFieldFunction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Rejestracja wlasnych elementow generowania swiata (typy funkcji gestosci i zrodlo biomow). */
public final class ModWorldgen {

	private ModWorldgen() {
	}

	public static void register() {
		Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE, id("range_field"), RangeFieldFunction.CODEC);
		Registry.register(BuiltInRegistries.BIOME_SOURCE, id("ranges"), RangeBiomeSource.CODEC);
		HigherMountainsMod.LOGGER.info("Zarejestrowano funkcje gestosci 'range_field' i zrodlo biomow 'ranges'.");
	}

	private static Identifier id(String path) {
		return Identifier.parse(HigherMountainsMod.MOD_ID + ":" + path);
	}
}
