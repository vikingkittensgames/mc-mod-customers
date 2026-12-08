package com.vikingkittens.mc.customers.effects;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServingStreakEffectTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void snapsTipChanceToTheCurrentStreakTier() {
        assertFalse(ServingStreakEffect.shouldTip(0.9F, 0.0F));

        assertTrue(ServingStreakEffect.shouldTip(1.9F, 0.24F));
        assertFalse(ServingStreakEffect.shouldTip(1.9F, 0.25F));
        assertTrue(ServingStreakEffect.shouldTip(2.9F, 0.49F));
        assertFalse(ServingStreakEffect.shouldTip(2.9F, 0.50F));
        assertTrue(ServingStreakEffect.shouldTip(3.9F, 0.74F));
        assertFalse(ServingStreakEffect.shouldTip(3.9F, 0.75F));

        assertTrue(ServingStreakEffect.shouldTip(4.0F, Math.nextDown(1.0F)));
    }
}
