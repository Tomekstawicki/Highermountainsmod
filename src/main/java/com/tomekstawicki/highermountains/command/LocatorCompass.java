package com.tomekstawicki.highermountains.command;

import java.util.Optional;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;

/**
 * Kompasy lokalizujace gory. Przepisy (data/highermountains/recipe/*.json) tworza zwykly kompas ze znacznikiem
 * "highermountains_locator" (low/medium/high/highest). Prawy przycisk myszy: kompas zaczyna wskazywac najblizsze
 * pasmo tego rodzaju (mechanizm jak kompas z magnetytem), a gracz dostaje wspolrzedne na czacie.
 */
public final class LocatorCompass {

	public static final String TAG = "highermountains_locator";

	private LocatorCompass() {
	}

	public static void register() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			CustomData data = stack.get(DataComponents.CUSTOM_DATA);
			if (data == null) {
				return InteractionResult.PASS;
			}
			String kind = data.copyTag().getStringOr(TAG, "");
			if (kind.isEmpty()) {
				return InteractionResult.PASS;
			}
			if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.SUCCESS;
			}
			int wanted = switch (kind) {
				case "low" -> 1;
				case "medium" -> 2;
				case "high" -> 3;
				case "highest" -> 4;
				default -> -1;
			};
			if (wanted < 0) {
				return InteractionResult.PASS;
			}
			if (serverLevel.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
				sp.sendSystemMessage(Component.literal("Ten kompas dziala tylko w Overworldzie."));
				return InteractionResult.CONSUME;
			}
			BlockPos pos = sp.blockPosition();
			RangeLocator.Result res = RangeLocator.find(serverLevel, pos.getX(), pos.getZ(), wanted);
			if (res == null) {
				sp.sendSystemMessage(Component.literal("Nie znaleziono tych gor w promieniu 100000 blokow."));
				return InteractionResult.CONSUME;
			}
			stack.set(DataComponents.LODESTONE_TRACKER,
				new LodestoneTracker(Optional.of(GlobalPos.of(serverLevel.dimension(), new BlockPos(res.x(), pos.getY(), res.z()))), false));
			int dist = (int) Math.hypot(res.x() - pos.getX(), res.z() - pos.getZ());
			sp.sendSystemMessage(Component.literal("Gory (" + res.biomeName() + "): X=" + res.x() + " Z=" + res.z()
				+ ", okolo " + dist + " blokow stad. Szczyt: X=" + res.peakX() + " Z=" + res.peakZ() + " (Y okolo " + res.expectedY() + ")."));
			return InteractionResult.CONSUME;
		});
	}
}
