package com.example.actualsodium.mixin;

import com.example.actualsodium.ActualSodiumDamageSources;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adjustments to {@link LivingEntity} for Actual Sodium's damage types.
 * <ul>
 *   <li>Bypasses Resistance and other magic-effect damage reduction for the
 *       instantly-lethal sodium-water reaction.</li>
 *   <li>Suppresses knockback for rain-exposure damage so the player is not
 *       pushed around by recurring rain hits.</li>
 * </ul>
 */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    /**
     * Bypasses magic-effect absorption (Resistance, etc.) for the
     * water-reaction damage type so it remains instantly lethal.
     */
    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("HEAD"), cancellable = true)
    private void actualSodium$bypassMagicAbsorb(DamageSource source, float amount,
                                                 CallbackInfoReturnable<Float> cir) {
        if (source.is(ActualSodiumDamageSources.SODIUM_WATER_REACTION)) {
            cir.setReturnValue(amount);
        }
    }

    /**
     * Suppresses the default knockback for rain-exposure damage so the
     * player is not nudged around by repeated rain hits.
     */
    @Inject(method = "dealDefaultKnockback", at = @At("HEAD"), cancellable = true)
    private void actualSodium$suppressRainKnockback(DamageSource source, float amount,
                                                     boolean flag, CallbackInfo ci) {
        if (source.is(ActualSodiumDamageSources.SODIUM_RAIN_EXPOSURE)) {
            ci.cancel();
        }
    }
}
