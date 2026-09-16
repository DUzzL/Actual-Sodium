package com.example.actualsodium;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Integration checks against Minecraft's real damage pipeline and loaded mixins. */
public class ActualSodiumGameTest {
    private static final BlockPos FEET = new BlockPos(3, 2, 3);

    private ServerPlayer player(GameTestHelper test, GameType mode) {
        var player = (ServerPlayer) test.makeMockServerPlayer(mode);
        player.connection = new ServerGamePacketListenerImpl(test.getLevel().getServer(),
                new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public boolean hasClientLoaded() { return true; }
        };
        player.setPos(Vec3.atBottomCenterOf(test.absolutePos(FEET)));
        player.setInvulnerableTime(0);
        return player;
    }

    private void armor(ServerPlayer player) {
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        // Vanilla applies equipment attribute modifiers during the player tick.
        Vec3 position = player.position();
        player.doTick();
        player.setPos(position);
    }

    @GameTest
    public void waterKillsThroughArmorAndResistance(GameTestHelper test) {
        var player = player(test, GameType.SURVIVAL);
        armor(player);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 4));
        player.setAbsorptionAmount(100);
        test.setBlock(FEET, Blocks.WATER);
        player.baseTick();
        test.assertTrue(player.isInWater(), "Test player must touch real water");
        test.assertTrue(WaterReactionHandler.checkAndApply(player), "Water must kill immediately");
        test.assertTrue(player.isDeadOrDying(), "Armor, absorption and Resistance must not save the player");
        test.assertFalse(WaterReactionHandler.checkAndApply(player), "Death must not trigger a second reaction");
        test.succeed();
    }

    @GameTest
    public void gameModesAndDryPlayers(GameTestHelper test) {
        for (var mode : GameType.values()) {
            var player = player(test, mode);
            boolean affected = mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
            test.assertValueEqual(SodiumPlayerRules.isAffected(player), affected, "Affected game mode");
            test.assertFalse(WaterReactionHandler.checkAndApply(player), "Dry players must survive");
            if (!affected) {
                test.setBlock(FEET, Blocks.WATER);
                player.baseTick();
                test.assertFalse(WaterReactionHandler.checkAndApply(player), "Creative and spectator must survive water");
                test.assertValueEqual(player.getHealth(), 20.0F, "Exempt player's health");
                test.setBlock(FEET, Blocks.AIR);
            }
        }
        test.succeed();
    }

    @GameTest(skyAccess = true)
    public void rainIntervalShelterAndArmor(GameTestHelper test) {
        var level = test.getLevel();
        test.setBiome(Biomes.PLAINS);
        level.setRainLevel(1);
        try {
            var player = player(test, GameType.SURVIVAL);
            test.assertTrue(level.isRainingAt(player.blockPosition()), "Test position must receive rain");
            for (int i = 0; i < 9; i++) RainDamageHandler.checkAndApply(player);
            test.assertValueEqual(player.getHealth(), 20.0F, "Rain must wait ten ticks");
            RainDamageHandler.checkAndApply(player);
            test.assertValueEqual(player.getHealth(), 16.0F, "Rain must deal four damage");
            player.setHealth(20);
            player.damageCooldownTime = 0;
            for (int i = 0; i < 9; i++) RainDamageHandler.checkAndApply(player);
            test.setBlock(FEET.above(3), Blocks.STONE);
            RainDamageHandler.checkAndApply(player);
            test.assertValueEqual(player.getHealth(), 20.0F, "Roof must prevent rain damage");
            test.setBlock(FEET.above(3), Blocks.AIR);
            RainDamageHandler.checkAndApply(player);
            test.assertValueEqual(player.getHealth(), 20.0F, "Shelter must reset exposure");
            RainDamageHandler.remove(player);
            armor(player);
            for (int i = 0; i < 10; i++) RainDamageHandler.checkAndApply(player);
            test.assertTrue(player.getHealth() > 16 && player.getHealth() < 20, "Armor must reduce rain damage; health=" + player.getHealth() + ", armor=" + player.getArmorValue());
            RainDamageHandler.remove(player);
        } finally {
            level.setRainLevel(0);
        }
        test.succeed();
    }

    @GameTest
    public void deathMessagesAndRainKnockback(GameTestHelper test) {
        var player = player(test, GameType.SURVIVAL);
        String expected = player.getDisplayName().getString() + " was involved in 2Na + 2H₂O → 2NaOH + H₂";
        var rain = ActualSodiumDamageSources.rainExposure(test.getLevel());
        var water = ActualSodiumDamageSources.waterReaction(test.getLevel());
        test.assertValueEqual(rain.getLocalizedDeathMessage(player).getString(), expected, "Rain death message");
        test.assertValueEqual(water.getLocalizedDeathMessage(player).getString(), expected, "Water death message");
        player.setDeltaMovement(Vec3.ZERO);
        player.dealDefaultKnockback(rain, 4, true);
        test.assertValueEqual(player.getDeltaMovement(), Vec3.ZERO, "Rain must not cause knockback");
        test.succeed();
    }

    @GameTest
    public void reactionPreservesBlocksAndTicksGeyser(GameTestHelper test) {
        test.setBlock(FEET, Blocks.GLASS);
        var manager = ReactionEffectManager.getInstance();
        manager.triggerReaction(test.getLevel(), Vec3.atCenterOf(test.absolutePos(FEET)));
        test.assertBlockPresent(Blocks.GLASS, FEET);
        for (int i = 0; i < 61; i++) manager.tickAll(test.getLevel());
        manager.removeAllForLevel(test.getLevel());
        test.succeed();
    }
}
