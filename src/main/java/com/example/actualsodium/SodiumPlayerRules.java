package com.example.actualsodium;

import net.minecraft.world.entity.player.Player;

/**
 * Centralised check for which players are subject to the sodium-water
 * reaction.
 */
public final class SodiumPlayerRules {

    private SodiumPlayerRules() {
    }

    /**
     * Returns {@code true} when the player is in Survival or Adventure mode
     * and therefore eligible for both water-reaction and rain-damage logic.
     */
    public static boolean isAffected(Player player) {
        return !player.isCreative() && !player.isSpectator();
    }
}
