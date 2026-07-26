package com.example.actualsodium;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;

/**
 * Centralized damage-source creation for Actual Sodium.
 * <p>
 * Because {@code DamageSources.source()} is private in Minecraft 26.2,
 * we construct {@link DamageSource} instances directly from the
 * level's damage-type registry.
 */
public final class ActualSodiumDamageSources {

    public static final ResourceKey<DamageType> SODIUM_WATER_REACTION =
            ResourceKey.create(Registries.DAMAGE_TYPE,
                    Identifier.fromNamespaceAndPath("actual_sodium", "sodium_water_reaction"));

    public static final ResourceKey<DamageType> SODIUM_RAIN_EXPOSURE =
            ResourceKey.create(Registries.DAMAGE_TYPE,
                    Identifier.fromNamespaceAndPath("actual_sodium", "sodium_rain_exposure"));

    private ActualSodiumDamageSources() {
    }

    /**
     * Creates the instantly-lethal water-reaction damage source.
     * This bypasses armour via the damage-type's {@code scaling=never} attribute.
     */
    public static DamageSource waterReaction(Level level) {
        var registry = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        var holder = registry.getOrThrow(SODIUM_WATER_REACTION);
        return new DamageSource(holder);
    }

    /**
     * Creates the armour-reduced rain-exposure damage source.
     */
    public static DamageSource rainExposure(Level level) {
        var registry = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE);
        var holder = registry.getOrThrow(SODIUM_RAIN_EXPOSURE);
        return new DamageSource(holder);
    }
}
