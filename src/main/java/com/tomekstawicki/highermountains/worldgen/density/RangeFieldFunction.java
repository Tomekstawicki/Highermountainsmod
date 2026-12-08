package com.tomekstawicki.highermountains.worldgen.density;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tomekstawicki.highermountains.HigherMountainsMod;
import com.tomekstawicki.highermountains.worldgen.range.RangeLayout;
import com.tomekstawicki.highermountains.worldgen.range.RangeSample;
import com.tomekstawicki.highermountains.worldgen.range.RangeSettings;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * Funkcja gestosci, ktora zwraca jedno z pol rozmieszczenia pasm gorskich (zalezne tylko od x i z).
 * Uzywana w plikach JSON: {"type": "highermountains:range_field", "field": "lift_offset"}.
 *
 * Ziarno pasm pochodzi z losowosci swiata (createRandom), wiec jest inne dla kazdego seeda,
 * ale takie samo dla wszystkich funkcji tego swiata (teren i biomy zawsze sie zgadzaja).
 */
public record RangeFieldFunction(Field field) implements DensityFunction {

	/** Ktore pole zwrocic. */
	public enum Field {
		/** O ile podniesc "offset" terenu Vanilla (lift w blokach / 128). 0 poza pasmami. */
		LIFT_OFFSET("lift_offset"),
		/** Rodzaj gor: 0 = brak, 1-4 = niskie, srednie, wysokie, najwyzsze. */
		TYPE("type");

		private final String id;

		Field(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		static Field byId(String id) {
			for (Field f : values()) {
				if (f.id.equals(id)) {
					return f;
				}
			}
			return null;
		}
	}

	/** Ile blokow wysokosci odpowiada jednej jednostce "offset" w funkcjach gestosci Vanilla. */
	public static final float BLOCKS_PER_OFFSET_UNIT = 128.0F;

	private static final Identifier SEED_ID = Identifier.parse("highermountains:ranges");

	private static final Codec<Field> FIELD_CODEC = Codec.STRING.comapFlatMap(name -> {
		Field f = Field.byId(name);
		return f == null ? DataResult.error(() -> "Unknown range field: " + name) : DataResult.success(f);
	}, Field::id);

	public static final MapCodec<RangeFieldFunction> CODEC = RecordCodecBuilder.mapCodec(
		i -> i.group(FIELD_CODEC.fieldOf("field").forGetter(RangeFieldFunction::field)).apply(i, RangeFieldFunction::new)
	);

	/** Tworzy uklad pasm dla swiata, do ktorego nalezy dany kontekst kompilacji. */
	public static RangeLayout createLayout(DensityFunction.CompileContext context) {
		long seed = context.createRandom(SEED_ID).nextLong();
		return new RangeLayout(seed, RangeSettings.fromConfig(HigherMountainsMod.config()));
	}

	@Override
	public DensitySampler compileSampler(final DensityFunction.CompileContext context) {
		return new Sampler(createLayout(context), this.field);
	}

	@Override
	public DensityFunction rewriteChildren(final DfRewriteRule rule) {
		return this;
	}

	@Override
	public Interval range() {
		return switch (this.field) {
			case LIFT_OFFSET -> Interval.of(0.0F, 16.0F);
			case TYPE -> Interval.of(0.0F, 4.0F);
		};
	}

	@Override
	public @DensityFunction.Axes int domainAxes() {
		// Zalezy tylko od x i z (nie od y): silnik policzy wartosc raz na kolumne.
		return DensityFunction.AXIS_X | DensityFunction.AXIS_Z;
	}

	@Override
	public MapCodec<RangeFieldFunction> codec() {
		return CODEC;
	}

	private record Sampler(RangeLayout layout, Field field) implements DensitySampler {

		@Override
		public float sampleValue(final SamplerContext context, final int blockX, final int blockY, final int blockZ) {
			return value(this.layout.sample(blockX, blockZ));
		}

		@Override
		public void sampleVolume(final SamplerContext context, final DensityBuffer outputBuffer, final DensityVolume volume) {
			int index = 0;
			for (int z = 0; z < volume.sizeZ(); z++) {
				int blockZ = volume.blockZ(z);
				for (int x = 0; x < volume.sizeX(); x++) {
					// Wartosc nie zalezy od y, wiec liczymy ja raz i wypelniamy cala kolumne.
					float v = value(this.layout.sample(volume.blockX(x), blockZ));
					outputBuffer.setRange(index, volume.sizeY(), v);
					index += volume.sizeY();
				}
			}
		}

		private float value(RangeSample sample) {
			return switch (this.field) {
				case LIFT_OFFSET -> (float) (sample.lift() / BLOCKS_PER_OFFSET_UNIT);
				case TYPE -> sample.typeId();
			};
		}
	}
}
