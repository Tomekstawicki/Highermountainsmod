package com.tomekstawicki.highermountains.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tomekstawicki.highermountains.worldgen.density.RangeFieldFunction;
import com.tomekstawicki.highermountains.worldgen.density.RangeFieldFunction.Field;
import com.tomekstawicki.highermountains.worldgen.range.MountainType;
import com.tomekstawicki.highermountains.worldgen.range.RangeSettings;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySamplerSet;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.phys.Vec3;

/**
 * Komendy pomocnicze do testowania moda (wymagaja uprawnien operatora):
 * <ul>
 *   <li>{@code /highermountains locate <low|medium|high|highest|any>} - znajduje najblizsze pasmo i jego szczyt;</li>
 *   <li>{@code /highermountains probe <x> <z>} - podaje wysokosc terenu i biom w danym miejscu
 *       (wygeneruje chunk, jesli jeszcze go nie ma).</li>
 * </ul>
 * Wynik "locate" jest liczony z TEGO SAMEGO ukladu pasm, z ktorego korzysta generator swiata.
 */
public final class RangeCommands {

	/** Krok przeszukiwania w "locate" (bloki). Pasma maja co najmniej kilkaset blokow, wiec nie przegapimy zadnego. */
	private static final int SEARCH_STEP = 128;
	private static final int SEARCH_RADIUS = 120_000;

	private RangeCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(
			Commands.literal("highermountains")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("locate")
					.then(Commands.argument("type", StringArgumentType.word())
						.executes(c -> locate(c.getSource(), StringArgumentType.getString(c, "type")))))
				.then(Commands.literal("probe")
					.then(Commands.argument("x", IntegerArgumentType.integer())
						.then(Commands.argument("z", IntegerArgumentType.integer())
							.executes(c -> probe(c.getSource(), IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "z"))))))
		));
	}

	private static int locate(CommandSourceStack source, String typeName) {
		int wanted;
		switch (typeName.toLowerCase()) {
			case "low" -> wanted = MountainType.LOW.id();
			case "medium" -> wanted = MountainType.MEDIUM.id();
			case "high" -> wanted = MountainType.HIGH.id();
			case "highest" -> wanted = MountainType.HIGHEST.id();
			case "any" -> wanted = 0;
			default -> {
				source.sendFailure(Component.literal("Nieznany rodzaj gor: " + typeName + " (uzyj: low, medium, high, highest, any)"));
				return 0;
			}
		}

		ServerLevel level = source.getLevel();
		RandomState randomState = level.getChunkSource().randomState();
		DensitySamplerSet samplers = randomState.samplersWithContext(SamplerContext.EMPTY_UNCACHED);
		DensityFunction typeField = new RangeFieldFunction(Field.TYPE);
		DensityFunction liftField = new RangeFieldFunction(Field.LIFT_OFFSET);

		Vec3 origin = source.getPosition();
		int ox = (int) Math.floor(origin.x);
		int oz = (int) Math.floor(origin.z);

		int foundX = 0;
		int foundZ = 0;
		int foundType = 0;
		boolean found = false;
		// Przeszukiwanie "pierscieniami" od najblizszego do najdalszego.
		for (int r = 0; r <= SEARCH_RADIUS && !found; r += SEARCH_STEP) {
			double bestDist = Double.MAX_VALUE;
			for (int i = -r; i <= r; i += SEARCH_STEP) {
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
		}

		if (!found) {
			source.sendFailure(Component.literal("LOCATE nie znaleziono gor typu " + typeName + " w promieniu " + SEARCH_RADIUS + " blokow"));
			return 0;
		}

		// Szczyt pasma: punkt o najwiekszym podniesieniu w poblizu znalezionego miejsca.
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
		MountainType mt = MountainType.fromId(foundType);
		String name = mt == null ? "?" : mt.biomeName();
		String message = "LOCATE type=" + name + " point=" + foundX + "," + foundZ + " peak=" + peakX + "," + peakZ
			+ " expectedY=" + expectedY + "  Teleport: /tp @s " + peakX + " " + (expectedY + 40) + " " + peakZ;
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int probe(CommandSourceStack source, int x, int z) {
		ServerLevel level = source.getLevel();
		int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
		Holder<Biome> biome = level.getBiome(new BlockPos(x, Math.max(level.getMinY(), surface - 1), z));
		String biomeName = biome.unwrapKey().map(Object::toString).orElse("?");
		String message = "PROBE x=" + x + " z=" + z + " surfaceY=" + surface + " biome=" + biomeName;
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}
}
