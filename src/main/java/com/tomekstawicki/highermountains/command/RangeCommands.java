package com.tomekstawicki.highermountains.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.tomekstawicki.highermountains.worldgen.range.MountainType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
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

	private RangeCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, environment) -> dispatcher.register(
			Commands.literal("highermountains")
				.then(Commands.literal("locate")
					.then(Commands.argument("type", StringArgumentType.word())
						.executes(c -> locate(c.getSource(), StringArgumentType.getString(c, "type")))))
				.then(Commands.literal("probe")
					.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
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

		Vec3 origin = source.getPosition();
		RangeLocator.Result res = RangeLocator.find(source.getLevel(), (int) Math.floor(origin.x), (int) Math.floor(origin.z), wanted);
		if (res == null) {
			source.sendFailure(Component.literal("Nie znaleziono gor typu " + typeName + " w promieniu 100000 blokow."));
			return 0;
		}
		String message = "LOCATE type=" + res.biomeName() + " point=" + res.x() + "," + res.z() + " peak=" + res.peakX() + "," + res.peakZ()
			+ " expectedY=" + res.expectedY() + "  Teleport: /tp @s " + res.peakX() + " " + (res.expectedY() + 40) + " " + res.peakZ();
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
