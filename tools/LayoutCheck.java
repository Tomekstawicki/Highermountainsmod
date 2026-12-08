import com.tomekstawicki.highermountains.worldgen.range.MountainType;
import com.tomekstawicki.highermountains.worldgen.range.RangeLayout;
import com.tomekstawicki.highermountains.worldgen.range.RangeSample;
import com.tomekstawicki.highermountains.worldgen.range.RangeSettings;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Test algorytmu rozmieszczania pasm POZA gra (czysta Java).
 * Uzycie: java LayoutCheck [liczba_seedow] [katalog_na_obrazy]
 * Konczy sie kodem 1, jesli ktorys warunek nie jest spelniony.
 */
public class LayoutCheck {

	static int failures = 0;

	static void check(boolean ok, String message) {
		System.out.println((ok ? "  OK    " : "  BLAD  ") + message);
		if (!ok) {
			failures++;
		}
	}

	public static void main(String[] args) throws Exception {
		int seeds = args.length > 0 ? Integer.parseInt(args[0]) : 6;
		String outDir = args.length > 1 ? args[1] : null;
		RangeSettings settings = RangeSettings.defaults();

		System.out.println("Ustawienia: odstep=" + settings.minGapBlocks() + " dlugosc<=" + settings.maxLengthBlocks()
				+ " szerokosc<=" + settings.maxWidthBlocks());

		long[] seedList = new long[seeds];
		for (int i = 0; i < seeds; i++) {
			seedList[i] = i == 0 ? 1234567L : (i * 0x9E3779B97F4A7C15L) ^ (i * 7919L);
		}

		// ---------- 1. Determinizm i niezaleznosc od kolejnosci ----------
		System.out.println("\n[1] Determinizm");
		RangeLayout a = new RangeLayout(seedList[0], settings);
		RangeLayout b = new RangeLayout(seedList[0], settings);
		boolean same = true;
		for (int i = 0; i < 20000; i++) {
			double x = (i * 7919L % 90000) - 45000;
			double z = (i * 104729L % 90000) - 45000;
			RangeSample s1 = a.sample(x, z);
			RangeSample s2 = b.sample(z, x); // inna kolejnosc zapytan na drugiej instancji
			RangeSample s3 = b.sample(x, z);
			if (s1.lift() != s3.lift() || s1.typeId() != s3.typeId()) {
				same = false;
			}
			if (s2 == null) {
				same = false;
			}
		}
		check(same, "ten sam seed daje identyczne wyniki niezaleznie od kolejnosci zapytan");

		// ---------- 2. Gwarancja odstepu (dokladna, geometryczna) ----------
		System.out.println("\n[2] Minimalny odstep miedzy pasmami (gwarancja geometryczna)");
		double worstGuarantee = Double.MAX_VALUE;
		int pairs = 0;
		for (long seed : seedList) {
			RangeLayout layout = new RangeLayout(seed, settings);
			int n = 25;
			RangeLayout.Range[][] grid = new RangeLayout.Range[2 * n + 1][2 * n + 1];
			for (int cx = -n; cx <= n; cx++) {
				for (int cz = -n; cz <= n; cz++) {
					grid[cx + n][cz + n] = layout.rangeInCell(cx, cz);
				}
			}
			for (int i = 0; i <= 2 * n; i++) {
				for (int j = 0; j <= 2 * n; j++) {
					RangeLayout.Range r1 = grid[i][j];
					if (r1 == null) continue;
					for (int di = -1; di <= 1; di++) {
						for (int dj = -1; dj <= 1; dj++) {
							if (di == 0 && dj == 0) continue;
							int ii = i + di, jj = j + dj;
							if (ii < 0 || jj < 0 || ii > 2 * n || jj > 2 * n) continue;
							RangeLayout.Range r2 = grid[ii][jj];
							if (r2 == null) continue;
							double d = Math.hypot(r1.centerX() - r2.centerX(), r1.centerZ() - r2.centerZ());
							double gap = d - r1.hardRadius() - r2.hardRadius();
							worstGuarantee = Math.min(worstGuarantee, gap);
							pairs++;
						}
					}
				}
			}
		}
		System.out.printf("  sprawdzono %d par sasiednich pasm, najgorszy gwarantowany odstep = %.0f blokow%n", pairs, worstGuarantee);
		check(worstGuarantee >= settings.minGapBlocks(), "gwarantowany odstep >= " + settings.minGapBlocks());

		// ---------- 3. Statystyki z probkowania ----------
		System.out.println("\n[3] Statystyki (probkowanie co 48 blokow, obszar 90000 x 90000 na seed)");
		Map<MountainType, List<Double>> peaks = new HashMap<>();
		Map<MountainType, Integer> rangeCount = new HashMap<>();
		Map<MountainType, List<double[]>> perRangePeak = new HashMap<>();
		double maxSlope = 0;
		long slopeOver15 = 0, slopeSamples = 0;
		double maxLength = 0, maxWidth = 0;
		double measuredMinGap = Double.MAX_VALUE;
		int step = 48, half = 45000;
		for (MountainType t : MountainType.values()) {
			peaks.put(t, new ArrayList<>());
			rangeCount.put(t, 0);
		}

		for (int si = 0; si < Math.min(seeds, 3); si++) {
			RangeLayout layout = new RangeLayout(seedList[si], settings);
			Map<Long, List<double[]>> pts = new HashMap<>();
			Map<Long, MountainType> types = new HashMap<>();
			Map<Long, RangeLayout.Range> info = new HashMap<>();
			int cells = (int) Math.ceil(half / (double) layout.cellSize()) + 1;
			for (int cx = -cells; cx <= cells; cx++) {
				for (int cz = -cells; cz <= cells; cz++) {
					RangeLayout.Range r = layout.rangeInCell(cx, cz);
					if (r != null) info.put(r.id(), r);
				}
			}
			int n = 2 * half / step;
			double[][] liftGrid = new double[n][n];
			for (int ix = 0; ix < n; ix++) {
				for (int iz = 0; iz < n; iz++) {
					double x = -half + ix * step, z = -half + iz * step;
					RangeSample s = layout.sample(x, z);
					liftGrid[ix][iz] = s.lift();
					if (s.inRange()) {
						pts.computeIfAbsent(s.rangeId(), k -> new ArrayList<>()).add(new double[]{x, z, s.lift()});
						types.put(s.rangeId(), s.type());
						peaks.get(s.type()).add(s.lift());
					}
				}
			}
			for (int ix = 1; ix < n - 1; ix++) {
				for (int iz = 1; iz < n - 1; iz++) {
					if (liftGrid[ix][iz] <= 0 && liftGrid[ix + 1][iz] <= 0) continue;
					double sx = Math.abs(liftGrid[ix + 1][iz] - liftGrid[ix][iz]) / step;
					double sz = Math.abs(liftGrid[ix][iz + 1] - liftGrid[ix][iz]) / step;
					double slope = Math.max(sx, sz);
					maxSlope = Math.max(maxSlope, slope);
					slopeSamples++;
					if (slope > 1.5) slopeOver15++;
				}
			}
			for (Map.Entry<Long, List<double[]>> e : pts.entrySet()) {
				RangeLayout.Range r = info.get(e.getKey());
				if (r == null) continue;
				rangeCount.merge(types.get(e.getKey()), 1, Integer::sum);
				double rangeMax = 0;
				for (double[] p : e.getValue()) rangeMax = Math.max(rangeMax, p[2]);
				perRangePeak.computeIfAbsent(types.get(e.getKey()), k -> new ArrayList<>())
						.add(new double[]{RangeSettings.BASE_SURFACE_Y + rangeMax, RangeSettings.BASE_SURFACE_Y + r.peakLift()});
				double minU = 1e9, maxU = -1e9, minV = 1e9, maxV = -1e9;
				for (double[] p : e.getValue()) {
					double dx = p[0] - r.centerX(), dz = p[1] - r.centerZ();
					double u = dx * r.cos() + dz * r.sin();
					double v = -dx * r.sin() + dz * r.cos();
					minU = Math.min(minU, u); maxU = Math.max(maxU, u);
					minV = Math.min(minV, v); maxV = Math.max(maxV, v);
				}
				maxLength = Math.max(maxLength, maxU - minU);
				maxWidth = Math.max(maxWidth, maxV - minV);
			}
			// Zmierzony odstep miedzy punktami roznych pasm (przyblizony, krok probkowania 48).
			List<Long> ids = new ArrayList<>(pts.keySet());
			for (int i = 0; i < ids.size(); i++) {
				for (int j = i + 1; j < ids.size(); j++) {
					RangeLayout.Range r1 = info.get(ids.get(i)), r2 = info.get(ids.get(j));
					if (r1 == null || r2 == null) continue;
					if (Math.hypot(r1.centerX() - r2.centerX(), r1.centerZ() - r2.centerZ()) > 14000) continue;
					for (double[] p : pts.get(ids.get(i))) {
						for (double[] q : pts.get(ids.get(j))) {
							measuredMinGap = Math.min(measuredMinGap, Math.hypot(p[0] - q[0], p[1] - q[1]));
						}
					}
				}
			}
		}
		System.out.println("  liczba pasm w probkach: " + rangeCount);
		System.out.printf("  najwieksza zmierzona dlugosc pasma = %.0f, szerokosc = %.0f (nominalnie <= %d / %d, tolerancja ok. +15%%)%n",
				maxLength, maxWidth, settings.maxLengthBlocks(), settings.maxWidthBlocks());
		check(maxLength <= settings.maxLengthBlocks() * 1.2, "dlugosc pasm w granicach");
		check(maxWidth <= settings.maxWidthBlocks() * 1.2, "szerokosc pasm w granicach");
		if (measuredMinGap < Double.MAX_VALUE) {
			System.out.printf("  zmierzony najmniejszy odstep miedzy roznymi pasmami = %.0f blokow%n", measuredMinGap);
			check(measuredMinGap >= settings.minGapBlocks(), "zmierzony odstep >= " + settings.minGapBlocks());
		}

		for (MountainType t : MountainType.values()) {
			List<Double> l = peaks.get(t);
			if (l.isEmpty()) {
				System.out.println("  " + t + ": brak probek");
				continue;
			}
			double[] arr = l.stream().mapToDouble(Double::doubleValue).sorted().toArray();
			double maxY = RangeSettings.BASE_SURFACE_Y + arr[arr.length - 1];
			double p50 = RangeSettings.BASE_SURFACE_Y + arr[arr.length / 2];
			double p90 = RangeSettings.BASE_SURFACE_Y + arr[(int) (arr.length * 0.90)];
			double p99 = RangeSettings.BASE_SURFACE_Y + arr[(int) (arr.length * 0.99)];
			System.out.printf("  %-8s: probek=%d  Y(p50)=%.0f  Y(p90)=%.0f  Y(p99)=%.0f  Y(max)=%.0f  (limit %d)%n",
					t, arr.length, p50, p90, p99, maxY, settings.maxPeakY(t));
			check(maxY <= settings.maxPeakY(t) + 1, t + ": szczyty nie przekraczaja limitu");
			if (t == MountainType.HIGHEST) {
				check(p99 < settings.highestMaxPeakY() - 50, "najwyzsze: tylko niewielka czesc terenu blisko limitu (p99 < limit-50)");
			}
		}
		for (MountainType mt : MountainType.values()) {
			List<double[]> l = perRangePeak.getOrDefault(mt, List.of());
			if (l.isEmpty()) continue;
			StringBuilder sb = new StringBuilder();
			double ratioSum = 0;
			double lowest = 1e9;
			for (double[] pr : l) {
				sb.append(String.format("%.0f/%.0f ", pr[0], pr[1]));
				ratioSum += (pr[0] - RangeSettings.BASE_SURFACE_Y) / (pr[1] - RangeSettings.BASE_SURFACE_Y);
				lowest = Math.min(lowest, pr[0]);
			}
			System.out.printf("  %-8s szczyt pasma (zmierzony/docelowy): %s%n    srednio %.0f%% celu, najnizszy szczyt pasma Y=%.0f%n",
					mt, sb, 100 * ratioSum / l.size(), lowest);
			if (mt == MountainType.HIGHEST) {
				check(lowest >= settings.highestMinPeakY() - 40, "kazde pasmo najwyzszych gor ma szczyt >= ~" + settings.highestMinPeakY());
			}
		}
		System.out.printf("  maksymalne nachylenie (lift na blok, krok 48) = %.2f; probki ze stokiem > 1.5: %.2f%%%n",
				maxSlope, 100.0 * slopeOver15 / Math.max(1, slopeSamples));
		check(maxSlope < 6.0, "brak pionowych scian (nachylenie < 6 blokow/blok przy kroku 48)");
		check(100.0 * slopeOver15 / Math.max(1, slopeSamples) < 10.0, "stromo (> 1.5) tylko lokalnie: < 10% terenu pasm");

		// ---------- 4. Obrazy ----------
		if (outDir != null) {
			new File(outDir).mkdirs();
			RangeLayout layout = new RangeLayout(seedList[0], settings);
			render(layout, -60000, -60000, 120000, 120, outDir + "/overview.png");
			// Zblizenia na najwyzsze pasmo, jakie znajdziemy.
			RangeLayout.Range best = null;
			for (long seed : seedList) {
				RangeLayout l2 = new RangeLayout(seed, settings);
				for (int cx = -6; cx <= 6; cx++) {
					for (int cz = -6; cz <= 6; cz++) {
						RangeLayout.Range r = l2.rangeInCell(cx, cz);
						if (r != null && r.type() == MountainType.HIGHEST) {
							if (best == null) {
								best = r;
								layout = l2;
							}
						}
					}
				}
			}
			if (best != null) {
				render(layout, (int) best.centerX() - 2000, (int) best.centerZ() - 2000, 4000, 4, outDir + "/highest.png");
			}
		}

		System.out.println(failures == 0 ? "\nWSZYSTKIE SPRAWDZENIA ZALICZONE" : "\nNIEZALICZONE SPRAWDZENIA: " + failures);
		System.exit(failures == 0 ? 0 : 1);
	}

	/** Rysuje mape wysokosci (kolor wg Y + cieniowanie) okna o boku "size" blokow, "blocksPerPixel" blokow na piksel. */
	static void render(RangeLayout layout, int x0, int z0, int size, int blocksPerPixel, String path) throws Exception {
		int n = size / blocksPerPixel;
		double[][] h = new double[n + 1][n + 1];
		int[][] type = new int[n + 1][n + 1];
		for (int i = 0; i <= n; i++) {
			for (int j = 0; j <= n; j++) {
				RangeSample s = layout.sample(x0 + (double) i * blocksPerPixel, z0 + (double) j * blocksPerPixel);
				h[i][j] = RangeSettings.BASE_SURFACE_Y + s.lift();
				type[i][j] = s.typeId();
			}
		}
		BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				double y = h[i][j];
				double shade = 0;
				if (blocksPerPixel <= 8) {
					double dx = h[i + 1][j] - h[i][j];
					double dz = h[i][j + 1] - h[i][j];
					shade = Math.max(-0.5, Math.min(0.5, (-dx - dz) / (blocksPerPixel * 2.0)));
				}
				int rgb;
				if (type[i][j] == 0) {
					rgb = 0xD8D8D8;
				} else {
					rgb = tint(y);
				}
				int r = (int) Math.max(0, Math.min(255, ((rgb >> 16) & 255) * (1 + shade)));
				int g = (int) Math.max(0, Math.min(255, ((rgb >> 8) & 255) * (1 + shade)));
				int bl = (int) Math.max(0, Math.min(255, (rgb & 255) * (1 + shade)));
				img.setRGB(i, j, (r << 16) | (g << 8) | bl);
			}
		}
		ImageIO.write(img, "png", new File(path));
		System.out.println("  zapisano obraz " + path + " (" + n + "x" + n + ", " + blocksPerPixel + " bloków/px)");
	}

	static int tint(double y) {
		double[][] stops = {
				{70, 90, 150, 70}, {150, 140, 180, 80}, {300, 150, 130, 90},
				{500, 130, 110, 100}, {700, 200, 200, 210}, {900, 255, 255, 255}};
		for (int i = 0; i < stops.length - 1; i++) {
			if (y <= stops[i + 1][0]) {
				double f = (y - stops[i][0]) / (stops[i + 1][0] - stops[i][0]);
				f = Math.max(0, Math.min(1, f));
				int r = (int) (stops[i][1] + f * (stops[i + 1][1] - stops[i][1]));
				int g = (int) (stops[i][2] + f * (stops[i + 1][2] - stops[i][2]));
				int b = (int) (stops[i][3] + f * (stops[i + 1][3] - stops[i][3]));
				return (r << 16) | (g << 8) | b;
			}
		}
		return 0xFFFFFF;
	}
}
