package com.vikingkittens.mc.customers.appearance;

import net.minecraft.network.chat.Component;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBoss;

final class DefaultCustomersVillagerAppearance
        implements CustomersVillagerAppearance {
    @Override
    public void configureBuyingCollision(CustomerVillagerEntity customer) {
        if (CustomerBoss.isBoss(customer)) {
            customer.setBuyingCollisionScale(1.25F);
        }
    }

    @Override
    public Component getName() {
        return Component.translatable(
                "appearance.customers.default"
        );
    }
}
