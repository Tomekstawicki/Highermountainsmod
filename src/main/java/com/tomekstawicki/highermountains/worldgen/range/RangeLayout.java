package com.tomekstawicki.highermountains.worldgen.range;

/**
 * Deterministyczne rozmieszczanie pasm gorskich i ich ksztalt. Zalezy WYLACZNIE od seeda i wspolrzednych,
 * wiec wynik jest taki sam niezaleznie od kolejnosci generowania chunkow.
 *
 * <h2>Jak to dziala (po ludzku)</h2>
 * <ol>
 *   <li><b>Siatka duzych komorek.</b> Swiat jest podzielony na kwadraty (ok. 11 km). W kazdej komorce
 *       jest najwyzej jedno pasmo (albo zadne). Komorki sa tak duze, a pasmo jest trzymane tak daleko od
 *       krawedzi komorki, ze dwa pasma z sasiednich komorek NIGDY nie zblizaja sie do siebie
 *       na mniej niz minimalny odstep (domyslnie 6000 blokow). To jest gwarancja matematyczna, nie szansa.</li>
 *   <li><b>Ksztalt.</b> Pasmo to wydluzona elipsa o losowym obrocie, zgieta i poszarpana szumem,
 *       wiec granice sa nieregularne i kazde pasmo wyglada inaczej.</li>
 *   <li><b>Wysokosc.</b> Od krawedzi do srodka: lagodne podnoze, potem masyw z grzbietami, dolinami
 *       i szczytami. Wynik to "lift" - o ile blokow podniesc zwykly teren Vanilla. Na krawedzi lift = 0,
 *       wiec nie ma pionowej sciany miedzy zwyklym terenem a goramii.</li>
 * </ol>
 *
 * Klasa jest niemutowalna po utworzeniu i bezpieczna do uzycia z wielu watkow.
 */
public final class RangeLayout {

	/** Prawdopodobienstwo, ze komorka w ogole ma pasmo (przed mnoznikiem z konfiguracji). */
	private static final double BASE_PRESENCE = 0.7;

	/** Udzialy rodzajow gor wsrod istniejacych pasm: niskie najczesciej, najwyzsze najrzadziej. */
	private static final double[] TYPE_WEIGHTS = {0.50, 0.30, 0.14, 0.06};

	/** Jak mocno szum poszarpuje krawedz (w jednostkach promienia elipsy). */
	private static final double EDGE_AMPLITUDE = 0.11;

	/** Zgiecie pasma: amplituda przesuniecia jako ulamek polowy szerokosci. */
	private static final double WARP_FRACTION = 0.30;

	/** Zapas na pozycje srodka pasma w komorce (bloki). */
	private static final double JITTER_ROOM = 5000;

	private final long seed;
	private final RangeSettings settings;
	private final int cellSize;
	private final double cellMargin;

	private final Noise2D warpX;
	private final Noise2D warpZ;
	private final Noise2D edge;
	private final Noise2D ridgeCoarse;
	private final Noise2D ridgeFine;
	private final Noise2D massif;
	private final Noise2D spike;
	private final Noise2D hill;

	public RangeLayout(long seed, RangeSettings settings) {
		this.seed = seed;
		this.settings = settings;

		// Najwiekszy mozliwy promien pasma od jego srodka (wzor odpowiada geometrii w rangeFor).
		double halfLength = settings.maxLengthBlocks() / 2.0;
		double halfWidth = settings.maxWidthBlocks() / 2.0;
		double maxRadius = hardRadius(halfLength, WARP_FRACTION * halfWidth);

		// Srodek pasma musi lezec co najmniej "polowa odstepu + promien" od kazdej krawedzi komorki.
		this.cellMargin = settings.minGapBlocks() / 2.0 + maxRadius;
		this.cellSize = (int) Math.ceil(2 * cellMargin + JITTER_ROOM);

		this.warpX = new Noise2D(Mix.hash(seed, 1, 0));
		this.warpZ = new Noise2D(Mix.hash(seed, 2, 0));
		this.edge = new Noise2D(Mix.hash(seed, 3, 0));
		this.ridgeCoarse = new Noise2D(Mix.hash(seed, 4, 0));
		this.ridgeFine = new Noise2D(Mix.hash(seed, 5, 0));
		this.massif = new Noise2D(Mix.hash(seed, 6, 0));
		this.spike = new Noise2D(Mix.hash(seed, 7, 0));
		this.hill = new Noise2D(Mix.hash(seed, 8, 0));
	}

	/** Gorna granica odleglosci od srodka pasma, poza ktora na pewno nie ma juz gor. */
	private static double hardRadius(double semiLong, double warpAmplitude) {
		return (1.0 + EDGE_AMPLITUDE) * semiLong + 1.42 * warpAmplitude;
	}

	public int cellSize() {
		return cellSize;
	}

	public RangeSettings settings() {
		return settings;
	}

	// ------------------------------------------------------------------------------------------
	// Pasma w komorkach
	// ------------------------------------------------------------------------------------------

	/** Opis jednego pasma (wylosowany z hasha komorki). */
	public record Range(
			long id, MountainType type, double centerX, double centerZ,
			double cos, double sin, double semiLong, double semiShort, double warpAmplitude,
			double hardRadius, double peakLift,
			double offX, double offZ) {
	}

	/** Zwraca pasmo lezace w danej komorce siatki albo null, jesli komorka jest pusta. */
	public Range rangeInCell(int cellX, int cellZ) {
		long h = Mix.hash(seed, cellX, cellZ);

		double presence = Math.min(0.95, BASE_PRESENCE * settings.frequencyMultiplier());
		if (Mix.unit(h, 0) >= presence) {
			return null;
		}

		// Rodzaj gor wedlug wag.
		double pick = Mix.unit(h, 1);
		MountainType type = MountainType.HIGHEST;
		double acc = 0;
		for (int i = 0; i < TYPE_WEIGHTS.length; i++) {
			acc += TYPE_WEIGHTS[i];
			if (pick < acc) {
				type = MountainType.values()[i];
				break;
			}
		}
		Profile p = profile(type);

		double room = cellSize - 2 * cellMargin;
		double cx = (double) cellX * cellSize + cellMargin + Mix.unit(h, 2) * room;
		double cz = (double) cellZ * cellSize + cellMargin + Mix.unit(h, 3) * room;

		double theta = Mix.unit(h, 4) * Math.PI;
		double halfLength = settings.maxLengthBlocks() / 2.0;
		double halfWidth = settings.maxWidthBlocks() / 2.0;
		double semiLong = p.lengthFrac * (0.8 + 0.2 * Mix.unit(h, 5)) * halfLength;
		double semiShort = p.widthFrac * (0.8 + 0.2 * Mix.unit(h, 6)) * halfWidth;
		semiShort = Math.min(semiShort, semiLong);

		double warp = WARP_FRACTION * semiShort;
		double hard = hardRadius(semiLong, warp);

		// Wysokosc szczytow tego konkretnego pasma (nie kazde pasmo siega maksimum).
		double maxLift = settings.maxPeakY(type) - RangeSettings.BASE_SURFACE_Y;
		double peakLift;
		if (type == MountainType.HIGHEST) {
			double minLift = settings.highestMinPeakY() - RangeSettings.BASE_SURFACE_Y;
			peakLift = minLift + Mix.unit(h, 7) * Math.max(0, maxLift - minLift);
		} else {
			peakLift = maxLift * (0.7 + 0.3 * Mix.unit(h, 7));
		}
		peakLift = Math.max(peakLift, p.footTop * 1.3);

		double offX = (Mix.unit(h, 8) - 0.5) * 200_000;
		double offZ = (Mix.unit(h, 9) - 0.5) * 200_000;

		return new Range(h, type, cx, cz, Math.cos(theta), Math.sin(theta), semiLong, semiShort, warp, hard, peakLift, offX, offZ);
	}

	// ------------------------------------------------------------------------------------------
	// Zapytanie o kolumne
	// ------------------------------------------------------------------------------------------

	public RangeSample sample(double x, double z) {
		int cellX = Math.floorDiv((int) Math.floor(x), cellSize);
		int cellZ = Math.floorDiv((int) Math.floor(z), cellSize);
		Range r = rangeInCell(cellX, cellZ);
		if (r == null) {
			return RangeSample.NONE;
		}
		return sampleRange(r, x, z);
	}

	/** Liczy t i lift dla punktu wzgledem konkretnego pasma. */
	public RangeSample sampleRange(Range r, double x, double z) {
		double dx = x - r.centerX;
		double dz = z - r.centerZ;
		if (dx * dx + dz * dz > r.hardRadius * r.hardRadius) {
			return RangeSample.NONE;
		}

		Profile p = profile(r.type);

		// Zgiecie pasma: wolny szum przesuwa punkty, wiec os pasma nie jest prosta.
		double fw = 1.0 / 900.0;
		double wx = warpX.fbm(x * fw + r.offX, z * fw + r.offZ, 2) * r.warpAmplitude;
		double wz = warpZ.fbm(x * fw + r.offX, z * fw + r.offZ, 2) * r.warpAmplitude;

		double px = dx + wx;
		double pz = dz + wz;
		double u = px * r.cos + pz * r.sin;
		double v = -px * r.sin + pz * r.cos;
		double rr = Math.sqrt((u / r.semiLong) * (u / r.semiLong) + (v / r.semiShort) * (v / r.semiShort));

		// Poszarpanie krawedzi: granica pasma jest nieregularna, ale zawsze w obrebie hardRadius.
		rr += EDGE_AMPLITUDE * edge.fbm(x / 700.0 + r.offX, z / 700.0 + r.offZ, 2);

		double t = 1.0 - rr;
		if (t <= 0) {
			return RangeSample.NONE;
		}
		if (t > 1) {
			t = 1;
		}

		return new RangeSample(r.type, t, lift(r, p, x, z, t), r.id);
	}

	// ------------------------------------------------------------------------------------------
	// Profil wysokosci
	// ------------------------------------------------------------------------------------------

	/** Cechy ksztaltu zalezne od rodzaju gor (to one sprawiaja, ze cztery rodzaje wygladaja inaczej). */
	private record Profile(
			double lengthFrac,   // dlugosc wzgledem maksimum z konfiguracji
			double widthFrac,    // szerokosc wzgledem maksimum
			double footFrac,     // jaka czesc promienia zajmuje podnoze
			double footTop,      // o ile blokow podnosi sie podnoze (na jego koncu)
			double contrast,     // jak mocno grzbiety/doliny roznicuja masyw (0-1)
			double spikes) {     // udzial ostrych, pojedynczych iglic (0-1)
	}

	private Profile profile(MountainType type) {
		double typicalWidthFrac = (double) settings.typicalWidthBlocks() / settings.maxWidthBlocks();
		double highestFoot = Math.max(60, 300 - RangeSettings.BASE_SURFACE_Y); // podnoze siega ok. Y=300
		return switch (type) {
			case LOW -> new Profile(0.40, 0.45, 0.22, 40, 0.75, 0.00);
			case MEDIUM -> new Profile(0.65, typicalWidthFrac, 0.30, 85, 0.85, 0.10);
			case HIGH -> new Profile(0.85, 0.85, 0.36, 140, 0.92, 0.20);
			case HIGHEST -> new Profile(1.00, 1.00, 0.45, highestFoot, 0.95, 0.26);
		};
	}

	private double lift(Range r, Profile p, double x, double z, double t) {
		// --- Podnoze: gladkie wznoszenie od 0 na krawedzi, z falistoscia (wzgorza). ---
		double hillN = 0.5 + 0.5 * hill.fbm(x / 600.0 + r.offX, z / 600.0 + r.offZ, 2);
		double footMul = 0.70 + 0.30 * hillN;
		double s = Math.min(1.0, t / p.footFrac);
		double foot = p.footTop * footMul * smooth(s);

		if (t <= p.footFrac) {
			return foot;
		}

		// --- Masyw: od konca podnoza do srodka pasma. ---
		// Obwiednia masywu rosnie powoli przez caly masyw (lagodne stoki, bez "muru"), a doliny moga
		// schodzic w niej prawie do poziomu podnoza (patrz contrast ponizej), wiec powstaje siec grzbietow.
		double q = Math.min(1.0, (t - p.footFrac) / ((1.0 - p.footFrac) * 0.90));
		double g = smooth(q);

		double variation = Noise2D.clamp(settings.terrainVariation(), 0.0, 3.0);
		double contrast = Noise2D.clamp(p.contrast * variation, 0.0, 0.95);

		// Rzezba. Grzbiety biegna GLOWNIE WZDLUZ osi pasma (cechy rozciagniete 1.8x wzdluz osi),
		// do tego poprzeczne ostrogi i szerokie masywy. Dzieki temu powstaja dlugie grzbiety rozdzielone
		// dolinami i przelecza, a nie koncentryczna kopula.
		double ddx = x - r.centerX;
		double ddz = z - r.centerZ;
		double ua = ddx * r.cos + ddz * r.sin;
		double va = -ddx * r.sin + ddz * r.cos;
		// Lekkie zgiecie grzbietow, zeby nie byly proste jak linijka.
		double bend = 200.0 * warpX.fbm(x / 500.0 + r.offX, z / 500.0 + r.offZ, 2);
		double coarse = ridgeCoarse.ridged((ua * 0.60) / 700.0 + r.offX, (va + bend) / 700.0 + r.offZ, 4);
		double cross = ridgeFine.ridged(x / 450.0 + r.offX, z / 450.0 + r.offZ, 3);
		double broad = 0.5 + 0.5 * massif.fbm(x / 1500.0 + r.offX, z / 1500.0 + r.offZ, 2);
		// Rozciagniecie na pelny zakres 0-1 (wartosci dobrane z pomiaru rozkladu szumu: p5 ~ 0.1, p95 ~ 0.75).
		double relief = Noise2D.clamp((0.65 * coarse + 0.20 * cross + 0.15 * broad - RELIEF_FLOOR) / RELIEF_SPAN, 0.0, 1.0);
		// Tylko tuz przy srodku pasma rzezba jest "podciagana" do maksimum: tam lezy glowny szczyt.
		// Potega > 1 poglebia doliny i zostawia wysoko tylko najlepsze grzbiety (mniej "plaskowyzu").
		relief = Math.pow(relief, 1.6);
		double e = p.spikes; // o jaka czesc wysokosci szczyty wystaja ponad linie grzbietow (0 = brak iglic)

		double shape = g * ((1.0 - contrast) + contrast * relief) * (1.0 - e);

		if (e > 0) {
			// Ostre, piramidalne szczyty (jak rogi/iglice prawdziwych gor) wyrastajace ponad grzbiety.
			// Siatka komorek ~380 blokow, w czesci z nich jeden szczyt w losowym punkcie.
			double best = 0.0;
			int ci = (int) Math.floor(x / HORN_CELL);
			int cj = (int) Math.floor(z / HORN_CELL);
			for (int i = ci - 1; i <= ci + 1; i++) {
				for (int j = cj - 1; j <= cj + 1; j++) {
					long h = Mix.hash(seed, i * 31L + 7, j * 17L + 3);
					if (Mix.unit(h, 11) > 0.55) {
						continue;
					}
					double px = (i + 0.15 + 0.7 * Mix.unit(h, 12)) * HORN_CELL;
					double pz = (j + 0.15 + 0.7 * Mix.unit(h, 13)) * HORN_CELL;
					double rad = HORN_RADIUS * (0.7 + 0.6 * Mix.unit(h, 14));
					double d = Math.hypot(x - px, z - pz);
					if (d >= rad) {
						continue;
					}
					// wysokosc czubka: wiekszosc blisko dolnej granicy, nieliczne najwyzsze
					double tip = (1.0 - e) + e * (0.55 + 0.40 * Math.pow(Mix.unit(h, 15), 2.0));
					best = Math.max(best, tip * (1.0 - d / rad));
				}
			}
			// szczyty rosna tylko w glebi masywu
			shape = Math.max(shape, best * g);
		}
		// Glowny szczyt pasma: zawsze najwyzszy, w srodku (gwarantuje docelowa wysokosc).
		double ddc = Math.hypot(ua / r.semiLong, va / r.semiShort);
		double mainRad = 0.45;
		if (ddc < mainRad) {
			shape = Math.max(shape, g * Math.pow(1.0 - ddc / mainRad, 1.2));
		}
		shape = Noise2D.clamp(shape, 0.0, 1.0);

		double base = p.footTop * footMul;
		return base + (r.peakLift - base) * shape;
	}

	/** Normalizacja rzezby tak, aby najwyzsze grzbiety zblizaly sie do 1 (dobrane na podstawie testu). */
	private static final double HORN_CELL = 420.0;
	private static final double HORN_RADIUS = 450.0;
	private static final double RELIEF_FLOOR = 0.14;
	private static final double RELIEF_SPAN = 0.58;

	/** Gladka krzywa 0 -> 1 z zerowa pochodna na koncach (brak ostrych zalaman). */
	private static double smooth(double s) {
		s = Noise2D.clamp(s, 0.0, 1.0);
		return s * s * (3.0 - 2.0 * s);
	}
}
