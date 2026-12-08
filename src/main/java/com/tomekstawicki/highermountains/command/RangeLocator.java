package com.tomekstawicki.highermountains.command;

import com.tomekstawicki.highermountains.worldgen.density.RangeFieldFunction;
import com.tomekstawicki.highermountains.worldgen.density.RangeFieldFunction.Field;
import com.tomekstawicki.highermountains.worldgen.range.MountainType;
import com.tomekstawicki.highermountains.worldgen.range.RangeSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Szuka najblizszego pasma gor danego rodzaju, korzystajac z TEGO SAMEGO ukladu pasm co generator swiata.
 * Wspolne dla komendy i kompasow.
 */
public final class RangeLocator {

	private static final int SEARCH_RADIUS = 100_000;

	private RangeLocator() {
	}

	/** Wynik wyszukiwania. {@code typeId} 1-4, {@code expectedY} to orientacyjna wysokosc szczytu. */
	public record Result(int typeId, int x, int z, int peakX, int peakZ, int expectedY) {
		public String biomeName() {
			MountainType t = MountainType.fromId(typeId);
			return t == null ? "?" : t.biomeName();
		}
	}

	/** @param wanted 1-4 dla konkretnego rodzaju, 0 dla dowolnego. Zwraca null, jesli nic nie znaleziono. */
	public static Result find(ServerLevel level, int ox, int oz, int wanted) {
		DensitySamplerSet samplers = level.getChunkSource().randomState().samplersWithContext(SamplerContext.EMPTY_UNCACHED);
		DensityFunction typeField = new RangeFieldFunction(Field.TYPE);
		DensityFunction liftField = new RangeFieldFunction(Field.LIFT_OFFSET);

		int foundX = 0;
		int foundZ = 0;
		int foundType = 0;
		boolean found = false;
		int r = 0;
		while (r <= SEARCH_RADIUS && !found) {
			int step = r < 8000 ? 128 : 256;
			double bestDist = Double.MAX_VALUE;
			for (int i = -r; i <= r; i += (r == 0 ? 1 : step)) {
				int[][] ring = r == 0
					? new int[][]{{ox, oz}}
					: new int[][]{{ox + i, oz - r}, {ox + i, oz + r}, {ox - r, oz + i}, {ox + r, oz + i}};
				for (int[] p : ring) {
					int type = Math.round(samplers.sampleValue(typeField, p[0], 0, p[1]));
					if (type > 0 && (wanted == 0 || type == wanted)) {
						double d = Math.hypot(p[0] - ox, p[1] - oz);
						if (d < bestDist) {
							bestDist = d;
							foundX = p[0];
							foundZ = p[1];
							foundType = type;
							found = true;
						}
					}
				}
			}
			r += step;
		}
		if (!found) {
			return null;
		}

		int peakX = foundX;
		int peakZ = foundZ;
		float peakLift = -1;
		for (int dx = -2200; dx <= 2200; dx += 32) {
			for (int dz = -2200; dz <= 2200; dz += 32) {
				int x = foundX + dx;
				int z = foundZ + dz;
				if (Math.round(samplers.sampleValue(typeField, x, 0, z)) != foundType) {
					continue;
				}
				float lift = samplers.sampleValue(liftField, x, 0, z);
				if (lift > peakLift) {
					peakLift = lift;
					peakX = x;
					peakZ = z;
				}
			}
		}
		int expectedY = RangeSettings.BASE_SURFACE_Y + Math.round(peakLift * RangeFieldFunction.BLOCKS_PER_OFFSET_UNIT);
		return new Result(foundType, foundX, foundZ, peakX, peakZ, expectedY);
	}
}
