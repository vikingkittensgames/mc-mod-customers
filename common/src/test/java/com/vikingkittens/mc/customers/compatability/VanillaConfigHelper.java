package com.vikingkittens.mc.customers.compatability;

import com.vikingkittens.mc.customers.config.CustomersConfig;

public final class VanillaConfigHelper implements IConfigHelper {
    @Override
    public boolean customerSpawnerRecipeEnabled() {
        return true;
    }

    @Override
    public boolean supplierSpawnerRecipeEnabled() {
        return true;
    }

    @Override
    public boolean customerLeaderboardRecipeEnabled() {
        return true;
    }

    @Override
    public int maxCounterDistance() {
        return 64;
    }

    @Override
    public int maxLeaderboardDistance() {
        return 64;
    }

    @Override
    public int defaultMaxCustomers() {
        return 4;
    }

    @Override
    public int customerGiveUpSeconds() {
        return 120;
    }

    @Override
    public boolean servedStreakEnabled() {
        return CustomersConfig.DEFAULT.servedStreakEnabled();
    }

    @Override
    public double servedStreakIncrease() {
        return CustomersConfig.DEFAULT.servedStreakIncrease();
    }

    @Override
    public double servedStreakPenalty() {
        return CustomersConfig.DEFAULT.servedStreakPenalty();
    }

    @Override
    public boolean buildCommandsEnabled() {
        return false;
    }

    @Override
    public boolean quickSellEnabled() {
        return true;
    }

    @Override
    public boolean customersAreInvulnerable() {
        return true;
    }

    @Override
    public boolean economyEnabled() {
        return true;
    }

    @Override
    public boolean economyUseVillagerShopSystem() {
        return true;
    }

    @Override
    public boolean economyUseProjectE() {
        return true;
    }

    @Override
    public boolean forceAutoCost() {
        return false;
    }
}
