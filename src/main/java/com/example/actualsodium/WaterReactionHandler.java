package com.example.actualsodium;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Detects water contact on affected players and applies the instantly-lethal
 * sodium-water reaction.
 * <p>
 * Called once per affected player per server tick.
 */
public final class WaterReactionHandler {

    private WaterReactionHandler() {
    }

    /**
     * Checks a single player for water contact and triggers the reaction
     * if necessary.
     *
     * @return {@code true} when the player died from the reaction this tick
     */
    public static boolean checkAndApply(ServerPlayer player) {
        if (!SodiumPlayerRules.isAffected(player)) {
            return false;
        }

        // Core water-contact check: is any part of the player's bounding box
        // intersecting water fluid?  This covers standing, swimming, flowing
        // water, partial contact and waterlogged blocks whose fluid overlaps
        // the player.
        if (!player.isInWater()) {
            return false;
        }

        ServerLevel level = player.level();
        DamageSource source = ActualSodiumDamageSources.waterReaction(level);

        // Determine if the player is already dead or in the process of dying.
        // We check before applying damage to avoid double-triggering.
        if (player.isDeadOrDying()) {
            return false;
        }

        // Apply lethal damage.  Because our Mixin bypasses magic-effect
        // absorption (Resistance) and the damage value far exceeds any
        // possible armour-reduced remainder, this kills regardless of gear.
        float lethalAmount = Float.MAX_VALUE;
        player.hurtServer(level, source, lethalAmount);

        // If the player died (totem did not save them, or totem saved but the
        // player is still in water), trigger the reaction effect.
        if (player.isDeadOrDying()) {
            triggerDeathEffect(level, player);
            return true;
        }

        // If the player survived (e.g. totem popped), the water check will
        // run again next tick – no cooldown, no immunity period.
        return false;
    }

    private static void triggerDeathEffect(ServerLevel level, ServerPlayer player) {
        ReactionEffectManager.getInstance()
                .triggerReaction(level, player.position());
    }
}
