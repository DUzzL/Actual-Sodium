package com.example.actualsodium.mixin;

import com.example.actualsodium.ActualSodiumDamageSources;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Intercepts {@link DamageSource#getLocalizedDeathMessage(LivingEntity)} so
 * that deaths caused by Actual Sodium's custom damage types produce the
 * required chemistry-themed death message.
 * <p>
 * <b>Why a Mixin is required:</b> Minecraft constructs death messages inside
 * {@code DamageSource} using the damage type's {@code message_id} translation
 * key.  Because the mod must work when installed <em>only</em> on a dedicated
 * server (where clients do not have the mod's language files), we cannot rely
 * on a translation key.  Instead, we inject into the message-construction
 * method and replace the result with a literal server-authored {@link Component}.
 * <p>
 * This Mixin is narrowly scoped: it only overrides the message when the damage
 * source matches one of Actual Sodium's registered damage-type keys.
 */
@Mixin(DamageSource.class)
public class DamageSourceMixin {

    @Inject(method = "getLocalizedDeathMessage", at = @At("HEAD"), cancellable = true)
    private void actualSodium$overrideDeathMessage(LivingEntity entity, CallbackInfoReturnable<Component> cir) {
        DamageSource self = (DamageSource) (Object) this;

        boolean isSodiumDamage = self.is(ActualSodiumDamageSources.SODIUM_WATER_REACTION)
                || self.is(ActualSodiumDamageSources.SODIUM_RAIN_EXPOSURE);

        if (!isSodiumDamage) {
            return;
        }

        // Build the message: "<PlayerName> was involved in 2Na + 2H₂O → 2NaOH + H₂"
        Component name = entity.getDisplayName();
        Component message = Component.empty()
                .append(name)
                .append(Component.literal(" was involved in 2Na + 2H₂O → 2NaOH + H₂"));

        cir.setReturnValue(message);
    }
}
