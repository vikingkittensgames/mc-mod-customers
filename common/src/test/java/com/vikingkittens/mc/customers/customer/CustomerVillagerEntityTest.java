package com.vikingkittens.mc.customers.customer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerVillagerEntityTest {
    @Test
    void appliesBuyingScaleToNormalDimensions() {
        EntityDimensions normal = EntityDimensions.scalable(0.6F, 1.95F);

        assertSame(normal, CustomerVillagerEntity.dimensionsAtScale(normal, 1.0F));
        EntityDimensions enlarged = CustomerVillagerEntity.dimensionsAtScale(normal, 1.25F);
        assertEquals(0.75F, enlarged.width());
        assertEquals(2.4375F, enlarged.height());
        assertEquals(0.6F, normal.width());
        assertEquals(1.95F, normal.height());
    }

    @Test
    void recordsOnlyNewServingPlayers() {
        UUID existingPlayer = UUID.randomUUID();
        UUID firstNewPlayer = UUID.randomUUID();
        UUID secondNewPlayer = UUID.randomUUID();
        Set<UUID> tradedWithPlayers = new HashSet<>(Set.of(existingPlayer));
        List<UUID> candidates = new ArrayList<>();
        candidates.add(existingPlayer);
        candidates.add(firstNewPlayer);
        candidates.add(firstNewPlayer);
        candidates.add(null);
        candidates.add(secondNewPlayer);

        List<UUID> addedPlayers =
                CustomerVillagerEntity.addNewTradedPlayers(
                        tradedWithPlayers,
                        candidates
                );

        assertEquals(List.of(firstNewPlayer, secondNewPlayer), addedPlayers);
        assertEquals(
                Set.of(existingPlayer, firstNewPlayer, secondNewPlayer),
                tradedWithPlayers
        );
    }

    @Test
    void sortsPaymentBoxesNearestToTheCustomer() {
        CustomerPaymentBoxBlockEntity far =
                mock(CustomerPaymentBoxBlockEntity.class);
        CustomerPaymentBoxBlockEntity nearest =
                mock(CustomerPaymentBoxBlockEntity.class);
        CustomerPaymentBoxBlockEntity middle =
                mock(CustomerPaymentBoxBlockEntity.class);
        when(far.getBlockPos()).thenReturn(new BlockPos(20, 0, 0));
        when(nearest.getBlockPos()).thenReturn(new BlockPos(2, 0, 0));
        when(middle.getBlockPos()).thenReturn(new BlockPos(8, 0, 0));

        assertEquals(
                List.of(nearest, middle, far),
                CustomerVillagerEntity.sortPaymentBoxesByDistance(
                        BlockPos.ZERO,
                        List.of(far, nearest, middle)
                )
        );
    }

    @Test
    void triesPaymentBoxesInOrderUntilOneAcceptsTheFullPayment() {
        CustomerPaymentBoxBlockEntity first =
                mock(CustomerPaymentBoxBlockEntity.class);
        CustomerPaymentBoxBlockEntity second =
                mock(CustomerPaymentBoxBlockEntity.class);
        CustomerPaymentBoxBlockEntity third =
                mock(CustomerPaymentBoxBlockEntity.class);
        ItemStack payment = new ItemStack(Items.EMERALD, 8);
        when(first.tryInsertPayment(payment)).thenReturn(false);
        when(second.tryInsertPayment(payment)).thenReturn(true);

        boolean inserted = CustomerVillagerEntity.tryInsertPayment(
                List.of(first, second, third),
                payment
        );

        assertTrue(inserted);
        var ordered = inOrder(first, second);
        ordered.verify(first).tryInsertPayment(payment);
        ordered.verify(second).tryInsertPayment(payment);
        verify(third, never()).tryInsertPayment(payment);
    }

    @Test
    void reportsWhenNoPaymentBoxCanAcceptTheFullPayment() {
        CustomerPaymentBoxBlockEntity first =
                mock(CustomerPaymentBoxBlockEntity.class);
        CustomerPaymentBoxBlockEntity second =
                mock(CustomerPaymentBoxBlockEntity.class);
        ItemStack payment = new ItemStack(Items.DIAMOND, 4);
        when(first.tryInsertPayment(payment)).thenReturn(false);
        when(second.tryInsertPayment(payment)).thenReturn(false);

        assertFalse(CustomerVillagerEntity.tryInsertPayment(
                List.of(first, second),
                payment
        ));
    }

    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void isInvulnerableByDefault() {
        CustomerVillagerEntity customer = mock(
                CustomerVillagerEntity.class,
                CALLS_REAL_METHODS
        );

        assertTrue(customer.isInvulnerableTo(mock(DamageSource.class)));
    }

    @Test
    void doesNotConvertToAZombieVillager() {
        CustomerVillagerEntity customer = mock(
                CustomerVillagerEntity.class,
                CALLS_REAL_METHODS
        );

        assertNull(customer.convertTo(EntityType.ZOMBIE_VILLAGER, false));
    }
    @Test
    void roundTripsCounterTargetBlockPosition() {
        BlockPos targetPosition = new BlockPos(10, 64, -20);
        DataWriter output = mock(DataWriter.class);
        CustomerVillagerEntity.saveCounterTargetBlockPos(output, targetPosition);
        verify(output).putBlockPos("CounterTargetBlockPos", targetPosition);

        DataReader input = mock(DataReader.class);
        when(input.getBlockPos("CounterTargetBlockPos"))
                .thenReturn(java.util.Optional.of(targetPosition));

        assertEquals(
                targetPosition,
                CustomerVillagerEntity.readCounterTargetBlockPos(input).orElseThrow()
        );
    }

    @Test
    void readsPersistedAppearanceContext() {
        CustomerVillagerEntity customer = mock(
                CustomerVillagerEntity.class,
                CALLS_REAL_METHODS
        );
        DataReader input = mock(DataReader.class);
        ResourceLocation appearance =
                ResourceLocation.parse("customers:monsters");
        doNothing().when(customer).setAppearanceId(appearance);
        doNothing().when(customer).setVariationSeed(0.75F);
        doNothing().when(customer).clearAdditionalProperties();
        doNothing().when(customer).setAdditionalProperties(Map.of());
        doNothing().when(customer).setSpawnerMode(CustomerSpawnerMode.NIGHT);
        doNothing().when(customer).setSpecial(true);
        when(input.getString("CustomersAppearance"))
                .thenReturn(Optional.of("customers:monsters"));
        when(input.getFloat("CustomersVariationSeed"))
                .thenReturn(Optional.of(0.75F));
        when(input.getString("CustomersAppearanceSpawnerMode"))
                .thenReturn(Optional.of(CustomerSpawnerMode.NIGHT.name()));
        when(input.getBoolean("CustomersAppearanceSpecial"))
                .thenReturn(true);

        customer.readAppearanceData(input);

        verify(customer).setAppearanceId(appearance);
        verify(customer).setVariationSeed(0.75F);
        verify(customer).clearAdditionalProperties();
        verify(customer).setAdditionalProperties(Map.of());
        verify(customer).setSpawnerMode(CustomerSpawnerMode.NIGHT);
        verify(customer).setSpecial(true);
    }
}
