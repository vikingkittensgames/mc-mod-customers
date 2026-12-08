package com.vikingkittens.mc.customers.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConfigTest {
    @Test
    void maxCounterDistanceDefaultsTo64() {
        assertEquals(64, Config.MAX_COUNTER_DISTANCE.getDefault());
    }

    @Test
    void maxLeaderboardDistanceDefaultsTo64() {
        assertEquals(64, Config.MAX_LEADERBOARD_DISTANCE.getDefault());
    }

    @Test
    void maxCustomersDefaultsTo4() {
        assertEquals(4, Config.MAX_CUSTOMERS.getDefault());
    }

    @Test
    void customerGiveUpSecondsDefaultsTo120() {
        assertEquals(120, Config.CUSTOMER_GIVE_UP_SECONDS.getDefault());
    }

    @Test
    void servedStreakConfigUsesTheSharedDefaults() {
        assertEquals(true, Config.SERVED_STREAK_ENABLED.getDefault());
        assertEquals(0.2D, Config.SERVED_STREAK_INCREASE.getDefault());
        assertEquals(-2.0D, Config.SERVED_STREAK_PENALTY.getDefault());
    }

    @Test
    void buildCommandsAreDisabledByDefault() {
        assertEquals(false, Config.ENABLE_BUILD_COMMANDS.getDefault());
    }

    @Test
    void quickSellIsEnabledByDefault() {
        assertEquals(true, Config.ENABLE_QUICK_SELL.getDefault());
    }

    @Test
    void customersAreInvulnerableByDefault() {
        assertEquals(true, Config.CUSTOMERS_ARE_INVULNERABLE.getDefault());
    }

    @Test
    void economyAndOptionalProvidersAreEnabledByDefault() {
        assertEquals(true, Config.ENABLE_ECONOMY.getDefault());
        assertEquals(true, Config.ECONOMY_USE_VILLAGER_SHOP_SYSTEM.getDefault());
        assertEquals(true, Config.ECONOMY_USE_PROJECT_E.getDefault());
    }

    @Test
    void automaticCostsAreNotForcedByDefault() {
        assertEquals(false, Config.FORCE_AUTO_COST.getDefault());
    }
}
