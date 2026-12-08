package com.tomekstawicki.highermountains.worldgen.biome;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;

import java.util.stream.Stream;

/**
 * Zrodlo biomow, ktore NIE zmienia zadnego biomu Vanilla poza pasmami gorskimi.
 *
 * Dziala jako "nakladka" na zwykle zrodlo biomow ({@code fallback}, w praktyce multi_noise z Vanilla).
 * Wewnatrz pasma funkcja gestosci "ridges" zwraca wartosc znacznika 3-6 (poza normalnym zakresem Vanilla
 * [-1, 1]); ten znacznik oznacza rodzaj gor 1-4. Wszedzie indziej pytanie jest przekazywane do Vanilla
 * bez zmian, wiec reszta swiata jest identyczna.
 */
public final class RangeBiomeSource extends BiomeSource {

	/** Wartosci powyzej tego progu uznajemy za znacznik pasma (Vanilla nigdy ich nie zwraca). */
	private static final float MARKER_THRESHOLD = 2.5F;

	public static final MapCodec<RangeBiomeSource> CODEC = RecordCodecBuilder.mapCodec(
		i -> i.group(
				BiomeSource.CODEC.fieldOf("fallback").forGetter(s -> s.fallback),
				Biome.CODEC.fieldOf("low").forGetter(s -> s.low),
				Biome.CODEC.fieldOf("medium").forGetter(s -> s.medium),
				Biome.CODEC.fieldOf("high").forGetter(s -> s.high),
				Biome.CODEC.fieldOf("highest").forGetter(s -> s.highest)
			)
			.apply(i, RangeBiomeSource::new)
	);

	private final BiomeSource fallback;
	private final Holder<Biome> low;
	private final Holder<Biome> medium;
	private final Holder<Biome> high;
	private final Holder<Biome> highest;

	public RangeBiomeSource(BiomeSource fallback, Holder<Biome> low, Holder<Biome> medium, Holder<Biome> high, Holder<Biome> highest) {
		this.fallback = fallback;
		this.low = low;
		this.medium = medium;
		this.high = high;
		this.highest = highest;
	}

	@Override
	protected MapCodec<? extends BiomeSource> codec() {
		return CODEC;
	}

	@Override
	protected Stream<Holder<Biome>> collectPossibleBiomes() {
		return Stream.concat(this.fallback.possibleBiomes().stream(), Stream.of(this.low, this.medium, this.high, this.highest));
	}

	/** Zwraca biom gorski dla znacznika albo null, jesli to zwykly teren Vanilla. */
	private Holder<Biome> decode(float marker) {
		if (!(marker > MARKER_THRESHOLD)) {
			return null;
		}
		int type = Math.round(marker - 2.0F);
		return switch (type) {
			case 1 -> this.low;
			case 2 -> this.medium;
			case 3 -> this.high;
			default -> this.highest;
		};
	}

	@Override
	public BiomeResolver createResolver(final Climate.Sampler sampler) {
		BiomeResolver base = this.fallback.createResolver(sampler);
		return (quartX, quartY, quartZ) -> {
			float marker = sampler.weirdness().sampleValue(QuartPos.toBlock(quartX), QuartPos.toBlock(quartY), QuartPos.toBlock(quartZ));
			Holder<Biome> mountain = this.decode(marker);
			return mountain != null ? mountain : base.getNoiseBiome(quartX, quartY, quartZ);
		};
	}

	@Override
	public BiomeResolver createResolverForChunk(
		final Climate.Sampler sampler,
		final int minQuartX,
		final int minQuartY,
		final int minQuartZ,
		final int quartSizeX,
		final int quartSizeY,
		final int quartSizeZ
	) {
		BiomeResolver base = this.fallback.createResolverForChunk(sampler, minQuartX, minQuartY, minQuartZ, quartSizeX, quartSizeY, quartSizeZ);
		DensityVolume volume = new DensityVolume(
			quartSizeX, quartSizeY, quartSizeZ, QuartPos.toBlock(minQuartX), QuartPos.toBlock(minQuartY), QuartPos.toBlock(minQuartZ), 4, 4, 4
		);
		DensityBuffer markers = DensityBuffer.createUnpooled(volume.size());
		sampler.weirdness().sampleVolume(markers, volume);
		return (quartX, quartY, quartZ) -> {
			int index = volume.indexUnchecked(quartX - minQuartX, quartY - minQuartY, quartZ - minQuartZ);
			Holder<Biome> mountain = this.decode(markers.get(index));
			return mountain != null ? mountain : base.getNoiseBiome(quartX, quartY, quartZ);
		};
	}
}
