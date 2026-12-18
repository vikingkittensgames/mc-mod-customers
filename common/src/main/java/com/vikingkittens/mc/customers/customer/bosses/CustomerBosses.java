package com.vikingkittens.mc.customers.customer.bosses;

import com.vikingkittens.mc.customers.customer.bosses.landry.CustomerBossLandry;
import com.vikingkittens.mc.customers.customer.bosses.landry.CustomerBossLandryProvider;
import com.vikingkittens.mc.customers.customer.bosses.robin.CustomerBossRobin;
import com.vikingkittens.mc.customers.customer.bosses.robin.CustomerBossRobinProvider;
import com.vikingkittens.mc.customers.customer.bosses.rory.CustomerBossRory;
import com.vikingkittens.mc.customers.customer.bosses.rory.CustomerBossRoryProvider;

public final class CustomerBosses {
    private CustomerBosses() {}

    public static void initialize() {
        CustomerBossRory.initialize();
        CustomerBossRoryProvider.initialize();
        CustomerBossRobin.initialize();
        CustomerBossRobinProvider.initialize();
        CustomerBossLandry.initialize();
        CustomerBossLandryProvider.initialize();
    }
}
