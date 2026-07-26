package com.example.actualsodium;

import net.minecraft.core.particles.GeyserParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Lightweight server-side manager for active geyser visual effects.
 * <p>
 * Each effect lives for {@link #GEYSER_DURATION_TICKS} ticks at a fixed
 * world position.  Particles are emitted at a restrained interval;
 * sounds play only at the start.
 * <p>
 * Effects are ticked once per server tick via {@link #tickAll(ServerLevel)}.
 */
public final class ReactionEffectManager {

    /** How long the geyser persists (≈3 seconds). */
    public static final int GEYSER_DURATION_TICKS = 60;

    /** Interval between geyser-particle spawns. */
    public static final int GEYSER_PARTICLE_INTERVAL = 4;

    /** Default {@code water_blocks} value for the native geyser particle. */
    public static final int GEYSER_WATER_BLOCKS = 3;

    /** Explosion power for the non-destructive death explosion. */
    public static final float EXPLOSION_POWER = 3.0F;

    // -----------------------------------------------------------------------
    // Singleton management
    // -----------------------------------------------------------------------

    private static final ReactionEffectManager INSTANCE = new ReactionEffectManager();

    private final List<ActiveGeyser> activeGeysers = new ArrayList<>();

    private ReactionEffectManager() {
    }

    public static ReactionEffectManager getInstance() {
        return INSTANCE;
    }

    // -----------------------------------------------------------------------
    // Public API
    // -----------------------------------------------------------------------

    /**
     * Triggers the full death reaction at {@code position}:
     * one non-destructive explosion followed by a 60-tick geyser.
     */
    public void triggerReaction(ServerLevel level, Vec3 position) {
        // 1. Non-destructive explosion (no fire, no block breaking)
        level.explode(
                null,                              // source entity
                position.x, position.y, position.z,
                EXPLOSION_POWER,
                Level.ExplosionInteraction.NONE    // no block destruction
        );

        // 2. Register persistent geyser effect
        activeGeysers.add(new ActiveGeyser(level, position, GEYSER_DURATION_TICKS));

        // 3. Play the eruption-start sound once
        level.playSound(
                null,
                position.x, position.y, position.z,
                SoundEvents.GEYSER_ERUPTION_START,
                SoundSource.BLOCKS,
                1.0F, 1.0F
        );
    }

    /**
     * Called once per server tick for each loaded dimension.
     * Advances all active geysers in the given level.
     */
    public void tickAll(ServerLevel level) {
        Iterator<ActiveGeyser> it = activeGeysers.iterator();
        while (it.hasNext()) {
            ActiveGeyser geyser = it.next();
            if (geyser.level != level) {
                continue;
            }
            geyser.tick();
            if (geyser.isExpired()) {
                it.remove();
            }
        }
    }

    /**
     * Removes all effects belonging to the given level.
     * Safe to call during shutdown.
     */
    public void removeAllForLevel(ServerLevel level) {
        activeGeysers.removeIf(g -> g.level == level);
    }

    /**
     * Removes every tracked effect immediately.
     */
    public void clearAll() {
        activeGeysers.clear();
    }

    // -----------------------------------------------------------------------
    // Inner: a single ticking geyser
    // -----------------------------------------------------------------------

    private static final class ActiveGeyser {
        final ServerLevel level;
        final Vec3 position;
        int remainingTicks;
        boolean playedActiveSound;

        ActiveGeyser(ServerLevel level, Vec3 position, int duration) {
            this.level = level;
            this.position = position;
            this.remainingTicks = duration;
        }

        void tick() {
            remainingTicks--;

            // Emit geyser particles at the configured interval
            if (remainingTicks % GEYSER_PARTICLE_INTERVAL == 0) {
                spawnGeyserParticle();
            }

            // Play the active sound once, a few ticks after the start sound
            if (!playedActiveSound && remainingTicks <= GEYSER_DURATION_TICKS - 10) {
                playedActiveSound = true;
                level.playSound(
                        null,
                        position.x, position.y, position.z,
                        SoundEvents.GEYSER_ERUPTION_ACTIVE,
                        SoundSource.BLOCKS,
                        0.8F, 1.0F
                );
            }
        }

        boolean isExpired() {
            return remainingTicks <= 0;
        }

        private void spawnGeyserParticle() {
            // Use the native 26.2 geyser emitter particle with water_blocks option
            var options = new GeyserParticleOptions(ParticleTypes.GEYSER, GEYSER_WATER_BLOCKS);
            level.sendParticles(
                    options,
                    position.x, position.y + 0.5, position.z,
                    1,          // count per emission
                    0.3, 0.1, 0.3,  // spread
                    0.0         // speed (handled by particle)
            );
        }
    }
}
