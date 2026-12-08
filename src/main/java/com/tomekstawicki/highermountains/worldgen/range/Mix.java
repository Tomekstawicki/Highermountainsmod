package com.tomekstawicki.highermountains.worldgen.range;

/**
 * Male funkcje mieszajace (SplitMix64). Daja powtarzalne "losowe" liczby z ziarna i wspolrzednych,
 * bez stanu globalnego, wiec wynik nie zalezy od kolejnosci generowania chunkow.
 */
final class Mix {

	private static final long GOLDEN = 0x9E3779B97F4A7C15L;

	private Mix() {
	}

	/** Nastepny stan generatora. */
	static long next(long state) {
		return state + GOLDEN;
	}

	/** Miesza stan do 64-bitowej liczby pseudolosowej. */
	static long finalize(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	/** Hash trzech liczb (ziarno + komorka siatki). */
	static long hash(long seed, long a, long b) {
		long h = finalize(next(seed) ^ (a * 0xD6E8FEB86659FD93L));
		h = finalize(next(h) ^ (b * 0xA0761D6478BD642FL));
		return h;
	}

	/** Liczba z przedzialu [0, 1) z 64-bitowego hasha. */
	static double unit(long hash) {
		return (hash >>> 11) * 0x1.0p-53;
	}

	/** Kolejna liczba [0,1) wyprowadzona z hasha i indeksu. */
	static double unit(long hash, int index) {
		return unit(finalize(hash + (index + 1) * GOLDEN));
	}
}
