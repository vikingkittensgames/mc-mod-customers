package com.vikingkittens.mc.customers.customer.ai;

import net.minecraft.world.entity.ai.goal.Goal;

import com.vikingkittens.mc.customers.customer.CustomerState;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

public class CustomerStopBuyingGoal extends Goal {
    private final CustomerVillagerEntity customer;

    public CustomerStopBuyingGoal(CustomerVillagerEntity customer) {
        this.customer = customer;
    }

    @Override
    public boolean canUse() {
        return customer.getState() == CustomerState.BUYING && customer.getOffers().isEmpty();
    }

    @Override
    public void start() {
        customer.setState(CustomerState.DONE_BUYING);
    }
}
