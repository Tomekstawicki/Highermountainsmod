package com.tomekstawicki.highermountains.worldgen.range;

/**
 * Prosty, deterministyczny szum gradientowy 2D (styl Perlina) zalezny tylko od ziarna.
 *
 * Celowo nie korzysta z klas Minecrafta: dzieki temu caly algorytm rozmieszczania gor
 * mozna testowac poza gra, a wynik zalezy wylacznie od seeda swiata i wspolrzednych.
 * Wartosci mieszcza sie z grubsza w przedziale [-1, 1].
 */
public final class Noise2D {

	private static final int SIZE = 256;
	private static final int MASK = SIZE - 1;

	private final byte[] perm = new byte[SIZE * 2];

	public Noise2D(long seed) {
		// Tasowanie tablicy permutacji generatorem SplitMix64 (powtarzalne dla danego ziarna).
		int[] p = new int[SIZE];
		for (int i = 0; i < SIZE; i++) {
			p[i] = i;
		}
		long state = seed;
		for (int i = SIZE - 1; i > 0; i--) {
			state = Mix.next(state);
			int j = (int) Math.floorMod(Mix.finalize(state), (long) (i + 1));
			int tmp = p[i];
			p[i] = p[j];
			p[j] = tmp;
		}
		for (int i = 0; i < SIZE * 2; i++) {
			perm[i] = (byte) p[i & MASK];
		}
	}

	/** Pojedyncza oktawa szumu gradientowego, wynik ok. [-1, 1]. */
	public double sample(double x, double z) {
		int xi = (int) Math.floor(x);
		int zi = (int) Math.floor(z);
		double xf = x - xi;
		double zf = z - zi;
		double u = fade(xf);
		double v = fade(zf);

		int x0 = xi & MASK;
		int z0 = zi & MASK;
		int x1 = (x0 + 1) & MASK;
		int z1 = (z0 + 1) & MASK;

		int aa = perm[(perm[x0] & 0xFF) + z0] & 0xFF;
		int ba = perm[(perm[x1] & 0xFF) + z0] & 0xFF;
		int ab = perm[(perm[x0] & 0xFF) + z1] & 0xFF;
		int bb = perm[(perm[x1] & 0xFF) + z1] & 0xFF;

		double n00 = grad(aa, xf, zf);
		double n10 = grad(ba, xf - 1, zf);
		double n01 = grad(ab, xf, zf - 1);
		double n11 = grad(bb, xf - 1, zf - 1);

		double nx0 = n00 + u * (n10 - n00);
		double nx1 = n01 + u * (n11 - n01);
		// Mnoznik 1.41 przeskalowuje typowy zakres szumu 2D do okolic [-1, 1].
		return (nx0 + v * (nx1 - nx0)) * 1.41;
	}

	/** Szum fraktalny (kilka oktaw), znormalizowany do ok. [-1, 1]. */
	public double fbm(double x, double z, int octaves) {
		double sum = 0;
		double amp = 1;
		double freq = 1;
		double norm = 0;
		for (int i = 0; i < octaves; i++) {
			// Przesuniecie kazdej oktawy, zeby nie nakladaly sie w punkcie (0,0).
			sum += amp * sample(x * freq + i * 31.7, z * freq - i * 17.3);
			norm += amp;
			amp *= 0.5;
			freq *= 2.0;
		}
		return clamp(sum / norm, -1, 1);
	}

	/**
	 * Szum "grzbietowy": wartosci blisko 1 tworza dlugie, ostre grzbiety, a blisko 0 doliny.
	 * Wynik w przedziale [0, 1].
	 */
	public double ridged(double x, double z, int octaves) {
		double sum = 0;
		double amp = 1;
		double freq = 1;
		double norm = 0;
		double weight = 1;
		for (int i = 0; i < octaves; i++) {
			double n = 1.0 - Math.abs(sample(x * freq + i * 13.1, z * freq + i * 47.9));
			n *= n;
			n *= weight;
			weight = clamp(n * 1.6, 0, 1);
			sum += n * amp;
			norm += amp;
			amp *= 0.5;
			freq *= 2.0;
		}
		return clamp(sum / norm, 0, 1);
	}

	private static double fade(double t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	private static double grad(int hash, double x, double z) {
		// 8 kierunkow gradientu.
		switch (hash & 7) {
			case 0: return x + z;
			case 1: return x - z;
			case 2: return -x + z;
			case 3: return -x - z;
			case 4: return x;
			case 5: return -x;
			case 6: return z;
			default: return -z;
		}
	}

	static double clamp(double v, double min, double max) {
		return v < min ? min : Math.min(v, max);
	}
}
