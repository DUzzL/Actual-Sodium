package com.example.actualsodium;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tracks per-player rain exposure and applies armour-reduced recurring
 * damage.
 * <p>
 * Damage is applied every {@link #RAIN_DAMAGE_INTERVAL} ticks while the
 * player is fully exposed to actual rain (not snow, not under a roof).
 * Exposure counters reset immediately when the player moves into shelter
 * or disconnects.
 */
public final class RainDamageHandler {

    /** Damage dealt per rain hit (before armour reduction). */
    public static final float RAIN_DAMAGE = 4.0F;

    /** Number of continuous exposed ticks before the next hit. */
    public static final int RAIN_DAMAGE_INTERVAL = 10;

    // Per-player exposure counters, keyed by UUID.
    private static final Map<UUID, Integer> exposureTicks = new HashMap<>();

    private RainDamageHandler() {
    }

    /**
     * Evaluates rain exposure for one player and applies damage if the
     * exposure threshold is reached.
     */
    public static void checkAndApply(ServerPlayer player) {
        if (!SodiumPlayerRules.isAffected(player)) {
            return;
        }

        if (player.isDeadOrDying()) {
            remove(player);
            return;
        }

        if (!isExposedToRain(player)) {
            // Player moved into shelter – reset immediately
            remove(player);
            return;
        }

        UUID id = player.getUUID();
        int ticks = exposureTicks.getOrDefault(id, 0) + 1;

        if (ticks >= RAIN_DAMAGE_INTERVAL) {
            // Apply armour-reduced damage through the normal vanilla pipeline
            DamageSource source = ActualSodiumDamageSources.rainExposure(player.level());
            player.hurtServer(player.level(), source, RAIN_DAMAGE);
            ticks = 0; // reset counter after a hit
        }

        exposureTicks.put(id, ticks);
    }

    /**
     * Removes stored exposure data for a player (call on disconnect).
     */
    public static void remove(ServerPlayer player) {
        exposureTicks.remove(player.getUUID());
    }

    /**
     * Clears all tracked exposure data.
     */
    public static void clearAll() {
        exposureTicks.clear();
    }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    /**
     * Determines whether the player is currently exposed to genuine rain.
     * <p>
     * All of the following must be true:
     * <ul>
     *   <li>The world is raining at the player's position (includes sky-access
     *       and temperature-based snow/rain discrimination).</li>
     *   <li>The biome's declared precipitation is {@code RAIN} (not {@code SNOW}
     *       or {@code NONE}).</li>
     * </ul>
     */
    private static boolean isExposedToRain(ServerPlayer player) {
        var level = player.level();
        BlockPos pos = player.blockPosition();

        // Quick exit: world-level rain state
        if (!level.isRaining()) {
            return false;
        }

        // Position-level check: sky visibility + biome temperature
        if (!level.isRainingAt(pos)) {
            return false;
        }

        // Double-check the biome's declared precipitation type.
        // isRainingAt() already uses temperature to separate rain from snow,
        // but an explicit check guards against edge cases.
        Biome.Precipitation precipitation = level.getBiome(pos).value()
                .getPrecipitationAt(pos, level.getSeaLevel());
        return precipitation == Biome.Precipitation.RAIN;
    }
}
