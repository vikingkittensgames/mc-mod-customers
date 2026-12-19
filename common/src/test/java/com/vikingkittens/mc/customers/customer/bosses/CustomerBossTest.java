package com.vikingkittens.mc.customers.customer.bosses;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.compatability.VillagerCUtils;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.customer.pets.mixin.CustomerPetMobAccessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class CustomerBossTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void identifiesBossesFromTheCurrentProfessionId() {
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);

        when(customer.getProfessionId()).thenReturn(ResourceLocation.parse("customers:customer_boss_robin"));
        assertTrue(CustomerBoss.isBoss(customer));

        when(customer.getProfessionId()).thenReturn(ResourceLocation.parse("customers:farmer"));
        assertFalse(CustomerBoss.isBoss(customer));
    }

    @Test
    void preservesSpawnedOffersAcrossProfessionChangeAndAllowsBossToUpdateThem() {
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class,
                withSettings().extraInterfaces(CustomerPetMobAccessor.class));
        VillagerData data = mock(VillagerData.class);
        RegistryAccess registries = mock(RegistryAccess.class);
        ResourceKey<VillagerProfession> profession = ResourceKey.create(
                Registries.VILLAGER_PROFESSION,
                ResourceLocation.parse("customers:customer_boss_test")
        );
        MerchantOffers spawnedOffers = new MerchantOffers();
        MerchantOffer originalOffer = mock(MerchantOffer.class);
        MerchantOffer bossOffer = mock(MerchantOffer.class);
        spawnedOffers.add(originalOffer);
        AtomicReference<MerchantOffers> currentOffers = new AtomicReference<>(spawnedOffers);
        when(customer.getVillagerData()).thenReturn(data);
        when(customer.registryAccess()).thenReturn(registries);
        when(customer.getOffers()).thenAnswer(invocation -> currentOffers.get());
        doAnswer(invocation -> {
            currentOffers.set(new MerchantOffers());
            return null;
        }).when(customer).setVillagerData(any(VillagerData.class));
        when(((CustomerPetMobAccessor) customer).customers$getGoalSelector())
                .thenReturn(mock(GoalSelector.class));

        CustomerBoss boss = new CustomerBoss(customer) {
            @Override
            public ResourceKey<VillagerProfession> getProfession() {
                return profession;
            }

            @Override
            public void updateOffers(MerchantOffers offers) {
                assertSame(spawnedOffers, offers);
                offers.add(bossOffer);
            }
        };

        try (MockedStatic<VillagerCUtils> villagerUtils = mockStatic(VillagerCUtils.class)) {
            villagerUtils.when(() -> VillagerCUtils.withProfession(data, registries, profession))
                    .thenReturn(data);
            boss.apply();
        }

        assertEquals(2, spawnedOffers.size());
        assertSame(originalOffer, spawnedOffers.get(0));
        assertSame(bossOffer, spawnedOffers.get(1));
        verify(customer).setOffers(spawnedOffers);
    }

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
