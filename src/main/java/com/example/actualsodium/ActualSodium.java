package com.example.actualsodium;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point for Actual Sodium.
 * <p>
 * Registers server-tick handlers for water-reaction and rain-damage logic,
 * and cleans up per-player state on disconnect and server shutdown.
 */
public class ActualSodium implements ModInitializer {

    public static final String MOD_ID = "actual_sodium";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Actual Sodium initializing – players will react to water like actual sodium.");

        // ---- Per-level tick: water reaction & rain damage ----
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            var manager = ReactionEffectManager.getInstance();

            // Tick active geyser effects for this dimension
            manager.tickAll(level);

            // Check every player in this dimension
            for (ServerPlayer player : level.players()) {
                WaterReactionHandler.checkAndApply(player);
                RainDamageHandler.checkAndApply(player);
            }
        });

        // ---- Player disconnect: clean up exposure tracking ----
        ServerPlayerEvents.LEAVE.register(player -> {
            RainDamageHandler.remove(player);
        });

        // ---- Server shutdown: remove all pending effects ----
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            ReactionEffectManager.getInstance().clearAll();
            RainDamageHandler.clearAll();
            LOGGER.info("Actual Sodium cleaned up.");
        });

        LOGGER.info("Actual Sodium initialized successfully.");
    }
}
