package com.tomekstawicki.highermountains.worldgen.range;

import com.tomekstawicki.highermountains.config.HigherMountainsConfig;

/**
 * Parametry rozmieszczania i ksztaltu pasm. Budowane z konfiguracji (ktora jest juz zwalidowana),
 * ale sama klasa nie zalezy od Minecrafta, wiec nadaje sie do testow poza gra.
 *
 * Wszystkie wysokosci to wspolrzedna Y; "lift" to podniesienie terenu ponad poziom Vanilla.
 */
public record RangeSettings(
		int minGapBlocks,
		int maxLengthBlocks,
		int typicalWidthBlocks,
		int maxWidthBlocks,
		double frequencyMultiplier,
		double terrainVariation,
		int lowMaxPeakY,
		int mediumMaxPeakY,
		int highMaxPeakY,
		int highestMaxPeakY,
		int highestMinPeakY
) {

	/**
	 * Zakladany sredni poziom terenu Vanilla pod gorami (lad, poza gorami Vanilla).
	 * Gory podnosza teren OD tego poziomu, wiec podniesienie = docelowy szczyt minus ta wartosc.
	 */
	public static final int BASE_SURFACE_Y = 70;

	public static RangeSettings defaults() {
		return fromConfig(new HigherMountainsConfig());
	}

	public static RangeSettings fromConfig(HigherMountainsConfig c) {
		return new RangeSettings(
				c.minRangeGapBlocks,
				c.maxRangeLengthBlocks,
				c.typicalRangeWidthBlocks,
				c.maxRangeWidthBlocks,
				c.rangeFrequencyMultiplier,
				c.terrainVariation,
				c.lowMaxPeakY,
				c.mediumMaxPeakY,
				c.highMaxPeakY,
				c.highestMaxPeakY,
				c.highestMinPeakY);
	}

	public int maxPeakY(MountainType type) {
		return switch (type) {
			case LOW -> lowMaxPeakY;
			case MEDIUM -> mediumMaxPeakY;
			case HIGH -> highMaxPeakY;
			case HIGHEST -> highestMaxPeakY;
		};
	}
}
