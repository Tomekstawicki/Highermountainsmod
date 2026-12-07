package com.tomekstawicki.highermountains.config;

/**
 * Ustawienia moda. Domyslne wartosci odpowiadaja specyfikacji projektu.
 *
 * Wszystkie wysokosci to wspolrzedna Y w blokach.
 * Klasa jest zwyklym kontenerem danych (wczytywanym z JSON przez {@link ConfigManager});
 * cala walidacja jest w {@link #sanitize()}, zeby bledne wartosci nigdy nie psuly swiata.
 */
public class HigherMountainsConfig {

	// ---------- Rozmieszczenie pasm ----------

	/** Mnoznik czestosci pasm. 1.0 = domyslnie, mniej = rzadziej. */
	public double rangeFrequencyMultiplier = 1.0;

	/** Minimalny odstep miedzy krawedziami roznych pasm (bloki). */
	public int minRangeGapBlocks = 6000;

	/** Maksymalna dlugosc pasma (bloki). */
	public int maxRangeLengthBlocks = 5000;

	/** Typowa szerokosc pasma (bloki). */
	public int typicalRangeWidthBlocks = 2000;

	/** Maksymalna szerokosc pasma (bloki). */
	public int maxRangeWidthBlocks = 3000;

	// ---------- Wysokosci szczytow ----------

	public int lowMaxPeakY = 300;
	public int mediumMaxPeakY = 500;
	public int highMaxPeakY = 700;
	public int highestMaxPeakY = 900;

	/** Dolna granica wysokosci szczytow w gorach najwyzszych. */
	public int highestMinPeakY = 650;

	// ---------- Koniec roslinnosci ----------

	public int lowVegetationLimitY = 190;
	public int mediumVegetationLimitY = 390;
	public int highVegetationLimitY = 590;
	public int highestVegetationLimitY = 740;

	// ---------- Snieg ----------

	/** Poczatek sniegu w gorach srednich. Wysokie i najwyzsze maja snieg w calym biomie. */
	public int mediumSnowLineY = 380;

	// ---------- Woda i lawa ----------

	/** Czy ograniczac naturalne zrodla wody i lawy powyzej granicy roslinnosci. */
	public boolean limitFluidsAboveVegetation = true;

	// ---------- Struktury ----------

	/** Czy ograniczac struktury na glownych masywach (nie dotyczy reszty swiata). */
	public boolean limitStructuresOnMassifs = true;

	// ---------- Ksztalt terenu ----------

	/** Intensywnosc zroznicowania terenu. 1.0 = domyslnie. */
	public double terrainVariation = 1.0;

	/**
	 * Naprawia bledne wartosci: przycina do bezpiecznych zakresow i pilnuje logicznej kolejnosci.
	 * Zwraca true, jesli cokolwiek zostalo zmienione (zeby mozna to zapisac w logu).
	 */
	public boolean sanitize() {
		boolean changed = false;

		changed |= setIfDifferent(clamp(rangeFrequencyMultiplier, 0.1, 5.0), v -> rangeFrequencyMultiplier = v, rangeFrequencyMultiplier);
		changed |= setIfDifferent(clamp(terrainVariation, 0.0, 3.0), v -> terrainVariation = v, terrainVariation);

		int gap = clamp(minRangeGapBlocks, 1000, 50000);
		int length = clamp(maxRangeLengthBlocks, 500, 20000);
		int maxWidth = clamp(maxRangeWidthBlocks, 500, 10000);
		int width = clamp(typicalRangeWidthBlocks, 300, maxWidth);
		changed |= gap != minRangeGapBlocks || length != maxRangeLengthBlocks
				|| maxWidth != maxRangeWidthBlocks || width != typicalRangeWidthBlocks;
		minRangeGapBlocks = gap;
		maxRangeLengthBlocks = length;
		maxRangeWidthBlocks = maxWidth;
		typicalRangeWidthBlocks = width;

		// Szczyty: rosnaco i w sensownym zakresie (gorna granica swiata ustalana jest w danych wymiaru).
		int low = clamp(lowMaxPeakY, 150, 1000);
		int medium = clamp(mediumMaxPeakY, low + 10, 1000);
		int high = clamp(highMaxPeakY, medium + 10, 1000);
		int highest = clamp(highestMaxPeakY, high + 10, 1000);
		int highestMin = clamp(highestMinPeakY, 200, highest);
		changed |= low != lowMaxPeakY || medium != mediumMaxPeakY || high != highMaxPeakY
				|| highest != highestMaxPeakY || highestMin != highestMinPeakY;
		lowMaxPeakY = low;
		mediumMaxPeakY = medium;
		highMaxPeakY = high;
		highestMaxPeakY = highest;
		highestMinPeakY = highestMin;

		// Roslinnosc musi konczyc sie ponizej szczytu danego rodzaju gor.
		int vegLow = clamp(lowVegetationLimitY, 70, lowMaxPeakY);
		int vegMedium = clamp(mediumVegetationLimitY, 70, mediumMaxPeakY);
		int vegHigh = clamp(highVegetationLimitY, 70, highMaxPeakY);
		int vegHighest = clamp(highestVegetationLimitY, 70, highestMaxPeakY);
		changed |= vegLow != lowVegetationLimitY || vegMedium != mediumVegetationLimitY
				|| vegHigh != highVegetationLimitY || vegHighest != highestVegetationLimitY;
		lowVegetationLimitY = vegLow;
		mediumVegetationLimitY = vegMedium;
		highVegetationLimitY = vegHigh;
		highestVegetationLimitY = vegHighest;

		int snow = clamp(mediumSnowLineY, 70, mediumMaxPeakY);
		changed |= snow != mediumSnowLineY;
		mediumSnowLineY = snow;

		return changed;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private static double clamp(double value, double min, double max) {
		if (Double.isNaN(value)) {
			return min;
		}
		return Math.max(min, Math.min(max, value));
	}

	private static boolean setIfDifferent(double newValue, java.util.function.DoubleConsumer setter, double oldValue) {
		setter.accept(newValue);
		return Double.compare(newValue, oldValue) != 0;
	}
}
