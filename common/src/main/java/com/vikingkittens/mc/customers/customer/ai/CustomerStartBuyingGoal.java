package com.vikingkittens.mc.customers.customer.ai;

import net.minecraft.world.entity.ai.goal.Goal;

import com.vikingkittens.mc.customers.customer.CustomerState;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;

public class CustomerStartBuyingGoal extends Goal {
    private final CustomerVillagerEntity customer;

    public CustomerStartBuyingGoal(CustomerVillagerEntity customer) {
        this.customer = customer;
    }

    @Override
    public boolean canUse() {
        return customer.getState() == CustomerState.BEFORE_BUYING;
    }

    @Override
    public void start() {
        customer.setState(CustomerState.BUYING);
    }
}
