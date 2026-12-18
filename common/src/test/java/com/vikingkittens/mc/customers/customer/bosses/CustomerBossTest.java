package com.vikingkittens.mc.customers.customer.bosses;

import org.junit.jupiter.api.Test;

import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.item.trading.MerchantOffers;

import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.pets.mixin.CustomerPetMobAccessor;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class CustomerBossTest {
    @Test
    void passesTheCustomersGoalsAndLiveOffersToTheBoss() {
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class,
                withSettings().extraInterfaces(CustomerPetMobAccessor.class));
        GoalSelector goals = mock(GoalSelector.class);
        MerchantOffers offers = new MerchantOffers();
        when(((CustomerPetMobAccessor) customer).customers$getGoalSelector()).thenReturn(goals);
        when(customer.getOffers()).thenReturn(offers);

        CustomerBoss boss = new CustomerBoss(customer) {
            @Override
            public void updateGoals(GoalSelector receivedGoals) {
                assertSame(goals, receivedGoals);
            }

            @Override
            public void updateOffers(MerchantOffers receivedOffers) {
                assertSame(offers, receivedOffers);
            }
        };

        boss.apply();

        verify(customer).setOffers(offers);
    }
}
