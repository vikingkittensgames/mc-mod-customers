package com.vikingkittens.mc.customers.customer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;
import com.vikingkittens.mc.customers.compatability.CustomersServices;
import com.vikingkittens.mc.customers.compatability.IConfigHelper;
import com.vikingkittens.mc.customers.compatability.ItemStackCUtils;
import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;
import com.vikingkittens.mc.customers.compatability.persistence.PersistedContainer;
import com.vikingkittens.mc.customers.compatability.persistence.PersistenceCUtils;
import com.vikingkittens.mc.customers.economy.Economy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerSpawnerBlockEntityTest {
    @AfterEach
    void clearLeaderboardCache() {
        CustomerLeaderboardCache.clear();
    }

    @Test
    void publishesSpawningStoppedOnceWhenSpawningBecomesIdle() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        ServerLevel level = mock(ServerLevel.class);
        when(type.isValid(state)).thenReturn(true);
        when(state.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE)).thenReturn(CustomerSpawnerMode.MANUAL);
        when(level.dimension()).thenReturn(Level.OVERWORLD);
        when(level.getEntitiesOfClass(eq(Player.class), any(), any())).thenReturn(List.of(mock(Player.class)));

        var spawner = spy(new CustomerSpawnerBlockEntity(type, BlockPos.ZERO, state));
        spawner.setLevel(level);
        doNothing().when(spawner).updateState();
        doNothing().when(spawner).updatePlayers();
        doReturn(0).when(spawner).getMaxCustomers();
        doReturn(0.0F).when(spawner).getProgress();

        List<CustomerEvents.SpawningStopped> events = new ArrayList<>();
        java.util.function.Consumer<CustomerEvents.SpawningStopped> listener = events::add;
        Runnable tickSpawner = () -> {
            for (int tick = 0; tick < 10; tick++) {
                CustomerSpawnerBlockEntity.tick(level, BlockPos.ZERO, state, spawner);
            }
        };

        CustomerEvents.SPAWNING_STOPPED.register(listener);
        try {
            doReturn(false).when(spawner).shouldBeSpawning();
            tickSpawner.run();
            assertTrue(events.isEmpty());

            doReturn(true).when(spawner).shouldBeSpawning();
            tickSpawner.run();
            assertTrue(events.isEmpty());

            doReturn(false).when(spawner).shouldBeSpawning();
            tickSpawner.run();
            tickSpawner.run();

            assertEquals(1, events.size());
            assertSame(level, events.getFirst().level());
            assertEquals(BlockPos.ZERO, events.getFirst().spawnerPosition());
            assertEquals(CustomerSpawnerMode.MANUAL, events.getFirst().spawnerMode());
        } finally {
            CustomerEvents.SPAWNING_STOPPED.unregister(listener);
        }
    }

    @Test
    void servingStreakChangesAndPersists() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        TestCustomerSpawnerBlockEntity source = new TestCustomerSpawnerBlockEntity(type, state);
        for (int index = 0; index < 5; index++) {
            source.scoreboardAddCustomerServed();
        }
        assertEquals(1.0F, source.getStreakScore());
        for (int index = 0; index < 10; index++) {
            source.scoreboardAddCustomerServed();
        }
        assertEquals(3.0F, source.getStreakScore());
        source.scoreboardAddCustomerGaveUp();
        assertEquals(1.0F, source.getStreakScore());
        source.scoreboardAddCustomerGaveUp();
        assertEquals(0.0F, source.getStreakScore());
        source.scoreboardAddCustomerServed();

        CompoundTag tag = new CompoundTag();
        source.saveTo(tag);
        TestCustomerSpawnerBlockEntity restored = new TestCustomerSpawnerBlockEntity(type, state);
        restored.loadFrom(tag);
        assertEquals(0.2F, restored.getStreakScore());
    }

    @Test
    void usesConfiguredStreakChangesAndClearsDisabledScores() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        TestCustomerSpawnerBlockEntity source = new TestCustomerSpawnerBlockEntity(type, state);
        TestCustomerSpawnerBlockEntity restored = new TestCustomerSpawnerBlockEntity(type, state);
        IConfigHelper config = mock(IConfigHelper.class);
        when(config.defaultMaxCustomers()).thenReturn(4);
        when(config.servedStreakEnabled()).thenReturn(true);
        when(config.servedStreakIncrease()).thenReturn(0.15D);
        when(config.servedStreakPenalty()).thenReturn(-0.25D);

        try (var services = mockStatic(CustomersServices.class, CALLS_REAL_METHODS)) {
            services.when(CustomersServices::config).thenReturn(config);
            source.scoreboardAddCustomerServed();
            source.scoreboardAddCustomerServed();
            assertEquals(0.3F, source.getStreakScore());
            source.scoreboardAddCustomerGaveUp();
            assertEquals(0.05F, source.getStreakScore());
            CompoundTag tag = new CompoundTag();
            source.saveTo(tag);

            when(config.servedStreakEnabled()).thenReturn(false);
            restored.loadFrom(tag);
            assertEquals(0.0F, restored.getStreakScore());
            source.scoreboardAddCustomerServed();
            assertEquals(0.0F, source.getStreakScore());

            when(config.servedStreakEnabled()).thenReturn(true);
            assertEquals(0.0F, restored.getStreakScore());
            assertEquals(0.0F, source.getStreakScore());
        }
    }

    @Test
    void persistsCustomName() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        Component name = Component.literal("Breakfast Rush");
        TestCustomerSpawnerBlockEntity source = new TestCustomerSpawnerBlockEntity(type, state);
        source.setCustomName(name);
        CompoundTag tag = new CompoundTag();
        source.saveTo(tag);
        TestCustomerSpawnerBlockEntity restored = new TestCustomerSpawnerBlockEntity(type, state);
        restored.loadFrom(tag);

        assertEquals(name, restored.getCustomName());
        assertEquals(name, restored.getDisplayName());
    }

    @Test
    void refreshesTheActiveLeaderboardOnlyWhenTheCacheChanges() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        CustomerSpawnerBlockEntity spawner =
                new CustomerSpawnerBlockEntity(type, BlockPos.ZERO, state);
        ServerLevel level = mock(ServerLevel.class);
        spawner.setLevel(level);
        CustomerLeaderboardBlockEntity farther =
                mock(CustomerLeaderboardBlockEntity.class);
        CustomerLeaderboardBlockEntity closer =
                mock(CustomerLeaderboardBlockEntity.class);

        CustomerLeaderboardCache.update(
                level,
                new BlockPos(8, 0, 0),
                farther
        );

        assertSame(farther, spawner.getActiveLevelLeaderboard(64));
        assertSame(farther, spawner.getActiveLevelLeaderboard(64));

        CustomerLeaderboardCache.update(
                level,
                new BlockPos(3, 0, 0),
                closer
        );

        assertSame(closer, spawner.getActiveLevelLeaderboard(64));
    }

    @Test
    void emitsShiftFinishedEventFromScoreboardData() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        CustomerSpawnerBlockEntity entity = new CustomerSpawnerBlockEntity(
                type,
                BlockPos.ZERO,
                state
        );
        ServerLevel level = mock(ServerLevel.class);
        entity.setLevel(level);
        UUID playerId = UUID.randomUUID();
        entity.scoreboardAddCustomer();
        entity.scoreboardAddCustomerServed();
        entity.scoreboardAddItemsWanted(5);
        entity.scoreboardAddItemsServed(playerId, 1);
        AtomicReference<CustomerEvents.ShiftFinished> emitted =
                new AtomicReference<>();

        entity.emitShiftFinished(
                CustomerSpawnerMode.LUNCH,
                1,
                emitted::set
        );

        CustomerEvents.ShiftFinished event = emitted.get();
        assertNotNull(event);
        assertSame(level, event.level());
        assertEquals(BlockPos.ZERO, event.spawnerPosition());
        assertEquals(CustomerSpawnerMode.LUNCH, event.spawnerMode());
        assertEquals(1, event.activeLevel());
        assertEquals(0.20F, event.percentage());
        assertEquals(1, event.totalCustomers());
        assertEquals(1, event.numCustomersServed());
        assertEquals(0, event.numCustomersGaveUp());
        assertEquals(5, event.totalItemsWanted());
        assertEquals(Map.of(playerId, 1), event.playerItemsServed());
        assertEquals(Map.of(), event.playerItemsCrafted());
    }

    @Test
    void emitsLeaderboardChangedWithPreviousAndNewScores() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        CustomerSpawnerBlockEntity spawner = new CustomerSpawnerBlockEntity(type, BlockPos.ZERO, state);
        ServerLevel level = mock(ServerLevel.class);
        spawner.setLevel(level);
        BlockPos leaderboardPosition = new BlockPos(8, 64, 8);
        CustomerLeaderboardBlockEntity leaderboard =
                new CustomerLeaderboardBlockEntity(type, leaderboardPosition, state);
        UUID previousPlayer = UUID.randomUUID();
        UUID changedPlayer = UUID.randomUUID();
        leaderboard.addScore(BlockPos.ZERO, CustomerSpawnerMode.LUNCH, 2, previousPlayer, 0.5F);
        spawner.scoreboardAddItemsWanted(4);
        spawner.scoreboardAddItemsServed(changedPlayer, 3);
        AtomicReference<CustomerEvents.LeaderboardChanged> emitted = new AtomicReference<>();

        spawner.sendScoresToLeaderboard(CustomerSpawnerMode.LUNCH, 1, leaderboard, emitted::set);

        CustomerEvents.LeaderboardChanged event = emitted.get();
        assertNotNull(event);
        assertSame(level, event.level());
        assertEquals(BlockPos.ZERO, event.spawnerPosition());
        assertEquals(CustomerSpawnerMode.LUNCH, event.spawnerMode());
        assertEquals(1, event.activeLevel());
        assertEquals(leaderboardPosition, event.leaderboardPosition());
        assertEquals(Map.of(previousPlayer, 0.5F), event.previousScores());
        assertEquals(Map.of(previousPlayer, 0.5F, changedPlayer, 0.75F), event.scores());
        assertEquals(Set.of(changedPlayer), event.changedPlayerIds());
    }

    @Test
    void doesNotEmitLeaderboardChangedWhenNoScoreImproves() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        CustomerSpawnerBlockEntity spawner = new CustomerSpawnerBlockEntity(type, BlockPos.ZERO, state);
        spawner.setLevel(mock(ServerLevel.class));
        CustomerLeaderboardBlockEntity leaderboard =
                new CustomerLeaderboardBlockEntity(type, BlockPos.ZERO, state);
        UUID playerId = UUID.randomUUID();
        leaderboard.addScore(BlockPos.ZERO, CustomerSpawnerMode.LUNCH, 1, playerId, 1.0F);
        spawner.scoreboardAddItemsWanted(4);
        spawner.scoreboardAddItemsServed(playerId, 3);
        AtomicReference<CustomerEvents.LeaderboardChanged> emitted = new AtomicReference<>();

        spawner.sendScoresToLeaderboard(CustomerSpawnerMode.LUNCH, 0, leaderboard, emitted::set);

        assertNull(emitted.get());
    }

    @Test
    void findsTheFirstLevelThePlayerHasNotPassed() {
        assertEquals(1, CustomerSpawnerBlockEntity.getFirstUnfinishedLevel(
                List.of(0, 1),
                levelIndex -> levelIndex == 0 ? 0.5D : 0.25D,
                levelIndex -> 0.4D
        ));
    }

    @Test
    void skipsLevelsWithoutConfiguredInventoryItems() {
        assertEquals(2, CustomerSpawnerBlockEntity.getFirstUnfinishedLevel(
                List.of(0, 2),
                levelIndex -> levelIndex == 0 ? 0.5D : 0.25D,
                levelIndex -> 0.4D
        ));
    }

    @Test
    void usesTheHighestConfiguredLevelAfterPassingEveryConfiguredLevel() {
        assertEquals(2, CustomerSpawnerBlockEntity.getFirstUnfinishedLevel(
                List.of(0, 2),
                levelIndex -> 1.0D,
                levelIndex -> 0.4D
        ));
    }

    @Test
    void loadsLegacyLevelDataBeforeBeingAttachedToALevel() {
        BlockEntityType<?> type = mock(BlockEntityType.class);
        BlockState state = mock(BlockState.class);
        when(type.isValid(state)).thenReturn(true);
        CustomerSpawnerBlockEntity entity = new CustomerSpawnerBlockEntity(
                type,
                BlockPos.ZERO,
                state
        );
        CompoundTag tag = new CompoundTag();
        tag.putInt(CustomerSpawnerBlockEntity.TAG_DATA_VERSION, 2);

        assertDoesNotThrow(() -> entity.readSpawnerData(PersistenceCUtils.reader(tag)));
    }

    @Test
    void usesTheLowestActiveLevelForAllNearbyPlayers() {
        UUID firstPlayer = UUID.randomUUID();
        UUID secondPlayer = UUID.randomUUID();

        assertEquals(1, CustomerSpawnerBlockEntity.getLowestActiveLevel(
                List.of(firstPlayer, secondPlayer),
                playerId -> playerId.equals(firstPlayer) ? 3 : 1
        ));
    }

    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    private static final class TestCustomerSpawnerBlockEntity extends CustomerSpawnerBlockEntity {
        private TestCustomerSpawnerBlockEntity(BlockEntityType<?> type, BlockState state) {
            super(type, BlockPos.ZERO, state);
        }

        private void saveTo(CompoundTag tag) {
            saveAdditional(tag, RegistryAccess.EMPTY);
        }

        private void loadFrom(CompoundTag tag) {
            loadAdditional(tag, RegistryAccess.EMPTY);
        }
    }

    /** Assigns a crafted stack across multiple active customers. */
    @Test
    void assignsCraftedItemsAcrossCustomersAndCreditsEveryItem() {
        UUID playerId = UUID.randomUUID();
        CustomerVillagerEntity first = mock(CustomerVillagerEntity.class);
        CustomerVillagerEntity second = mock(CustomerVillagerEntity.class);
        ItemStack input = new ItemStack(Items.BREAD, 10);
        ItemStack firstRemainder = new ItemStack(Items.BREAD, 4);
        CustomerItemScores craftedScores = new CustomerItemScores();
        when(first.tryAssignCraftedOffer(input)).thenReturn(firstRemainder);
        when(second.tryAssignCraftedOffer(firstRemainder)).thenReturn(null);

        ItemStack result = CustomerSpawnerBlockEntity.tryAssignCraftedItem(
                List.of(first, second),
                craftedScores,
                playerId,
                input
        );

        assertNull(result);
        assertEquals(10, craftedScores.playerScores().get(playerId));
    }

    /** Returns the unmatched portion and credits only assigned item units. */
    @Test
    void partiallyAssignsCraftedItems() {
        UUID playerId = UUID.randomUUID();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        ItemStack input = new ItemStack(Items.BREAD, 10);
        ItemStack remainder = new ItemStack(Items.BREAD, 3);
        CustomerItemScores craftedScores = new CustomerItemScores();
        when(customer.tryAssignCraftedOffer(input)).thenReturn(remainder);

        ItemStack result = CustomerSpawnerBlockEntity.tryAssignCraftedItem(
                List.of(customer),
                craftedScores,
                playerId,
                input
        );

        assertSame(remainder, result);
        assertEquals(7, craftedScores.playerScores().get(playerId));
    }

    /** Leaves the score unchanged when no customer wants the item. */
    @Test
    void doesNotCreditUnassignedCraftedItems() {
        UUID playerId = UUID.randomUUID();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        ItemStack input = new ItemStack(Items.IRON_INGOT, 8);
        CustomerItemScores craftedScores = new CustomerItemScores();
        when(customer.tryAssignCraftedOffer(input)).thenReturn(input);

        ItemStack result = CustomerSpawnerBlockEntity.tryAssignCraftedItem(
                List.of(customer),
                craftedScores,
                playerId,
                input
        );

        assertSame(input, result);
        assertFalse(craftedScores.playerScores().containsKey(playerId));
    }
    /** Previews assignable demand across customers without changing scores. */
    @Test
    void previewsCraftedAssignmentAcrossCustomers() {
        CustomerVillagerEntity first =
                mock(CustomerVillagerEntity.class);
        CustomerVillagerEntity second =
                mock(CustomerVillagerEntity.class);
        when(first.getAssignableCraftedItemCount(any(ItemStack.class)))
                .thenReturn(6);
        when(second.getAssignableCraftedItemCount(any(ItemStack.class)))
                .thenReturn(4);

        int assignable =
                CustomerSpawnerBlockEntity
                        .getAssignableCraftedItemCount(
                                List.of(first, second),
                                new ItemStack(Items.BREAD, 10)
                        );

        assertEquals(10, assignable);
    }

    /** Rebuilds reservations without requiring or changing player scores. */
    @Test
    void reservesCraftedItemsWithoutAwardingMoreCredit() {
        CustomerVillagerEntity first =
                mock(CustomerVillagerEntity.class);
        CustomerVillagerEntity second =
                mock(CustomerVillagerEntity.class);
        ItemStack input = new ItemStack(Items.BREAD, 10);
        ItemStack firstRemainder = new ItemStack(Items.BREAD, 4);
        when(first.tryAssignCraftedOffer(input))
                .thenReturn(firstRemainder);
        when(second.tryAssignCraftedOffer(firstRemainder))
                .thenReturn(null);

        ItemStack result =
                CustomerSpawnerBlockEntity.tryReserveCraftedItem(
                        List.of(first, second),
                        input
                );

        assertNull(result);
        verify(first).tryAssignCraftedOffer(input);
        verify(second).tryAssignCraftedOffer(firstRemainder);
    }

    @Test
    void releasesCraftedReservationsAcrossCustomers() {
        CustomerVillagerEntity first =
                mock(CustomerVillagerEntity.class);
        CustomerVillagerEntity second =
                mock(CustomerVillagerEntity.class);
        when(first.releaseCraftedOfferAssignment(
                any(ItemStack.class)
        )).thenReturn(6);
        when(second.releaseCraftedOfferAssignment(
                any(ItemStack.class)
        )).thenReturn(4);

        int released =
                CustomerSpawnerBlockEntity
                        .releaseCraftedItemAssignment(
                                List.of(first, second),
                                new ItemStack(Items.BREAD, 10)
                        );

        assertEquals(10, released);
        verify(first).releaseCraftedOfferAssignment(
                argThat(stack -> stack.getCount() == 10)
        );
        verify(second).releaseCraftedOfferAssignment(
                argThat(stack -> stack.getCount() == 4)
        );
    }
    @Test
    void clampsPersistedMaximumCustomersToUiRange() {
        assertEquals(
                1,
                CustomerSpawnerBlockEntity.clampMaxCustomers(0)
        );
        assertEquals(
                50,
                CustomerSpawnerBlockEntity.clampMaxCustomers(50)
        );
        assertEquals(
                99,
                CustomerSpawnerBlockEntity.clampMaxCustomers(100)
        );
    }

    @Test
    void createsNoOffersFromEmptyInventory() {
        MerchantOffers offers = getOffers(
                RandomSource.create(1L),
                new PersistedContainer(9, () -> {}),
                createItem(),
                createItem()
        );

        assertTrue(offers.isEmpty());
    }

    @Test
    void allowsFormerConfigurationItemsAsCustomerChoices() {
        Item paymentItem = createItem();
        Item maximumItem = createItem();
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, new ItemStack(paymentItem, 4));
        inventory.setItem(1, new ItemStack(maximumItem, 7));

        MerchantOffers offers = getOffers(
                RandomSource.create(1L),
                inventory,
                paymentItem,
                maximumItem
        );

        assertEquals(1, offers.size());
        assertTrue(
                offers.get(0).getItemCostA().item().value()
                                == paymentItem
                        || offers.get(0).getItemCostA().item().value()
                                == maximumItem
        );
    }

    @Test
    void createsOfferWithDefaultPaymentAndSingleItemCount() {
        Item paymentItem = createItem();
        Item maximumItem = createItem();
        Item wantedItem = createItem();
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, new ItemStack(wantedItem));

        MerchantOffer offer = getOffers(
                RandomSource.create(1L),
                inventory,
                paymentItem,
                maximumItem
        ).get(0);

        assertSame(wantedItem, offer.getItemCostA().item().value());
        assertEquals(1, offer.getItemCostA().count());
        assertSame(paymentItem, offer.getResult().getItem());
        assertEquals(1, offer.getResult().getCount());
    }

    @Test
    void scalesTheFullStackPriceDownForTheRequestedItemCount() {
        Item paymentItem = createItem();
        Item maximumItem = createItem();
        Item wantedItem = createItem();
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, new ItemStack(wantedItem, 5));
        inventory.setItem(8, new ItemStack(paymentItem, 2));
        RandomSource random = mock(RandomSource.class);
        when(random.nextIntBetweenInclusive(1, 5)).thenReturn(3);

        MerchantOffer offer = getOffers(
                random,
                inventory,
                paymentItem,
                maximumItem
        ).get(0);

        assertEquals(3, offer.getItemCostA().count());
        assertEquals(1, offer.getResult().getCount());
    }

    @Test
    void usesAnyNinthSlotStackAsRowPayment() {
        Item defaultPaymentItem = createItem();
        Item configuredPaymentItem = createItem();
        Item wantedItem = createItem();
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, new ItemStack(wantedItem, 5));
        inventory.setItem(
                8,
                new ItemStack(configuredPaymentItem, 3)
        );
        RandomSource random = mock(RandomSource.class);
        when(random.nextIntBetweenInclusive(1, 5)).thenReturn(2);

        MerchantOffer offer = getOffers(
                random,
                inventory,
                defaultPaymentItem,
                createItem()
        ).get(0);

        assertSame(
                configuredPaymentItem,
                offer.getResult().getItem()
        );
        assertEquals(1, offer.getResult().getCount());
    }

    @Test
    void choosesOnlyOneCandidateFromEachSelectedRow() {
        Item paymentItem = createItem();
        Item maximumItem = createItem();
        Item firstItem = createItem();
        Item secondItem = createItem();
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, new ItemStack(firstItem));
        inventory.setItem(1, new ItemStack(secondItem));
        RandomSource random = mock(RandomSource.class);
        when(random.nextInt(2)).thenReturn(1);

        MerchantOffers offers = getOffers(
                random,
                inventory,
                paymentItem,
                maximumItem
        );

        assertEquals(1, offers.size());
        assertSame(
                secondItem,
                offers.get(0).getItemCostA().item().value()
        );
    }

    @Test
    void createsOfferForEachSelectedPopulatedRow() {
        Item paymentItem = createItem();
        Item maximumItem = createItem();
        PersistedContainer inventory = new PersistedContainer(18, () -> {});
        inventory.setItem(0, new ItemStack(createItem()));
        inventory.setItem(9, new ItemStack(createItem()));
        RandomSource random = mock(RandomSource.class);
        when(random.nextIntBetweenInclusive(1, 2)).thenReturn(2);
        when(random.nextInt(anyInt())).thenReturn(0);

        MerchantOffers offers = getOffers(
                random,
                inventory,
                paymentItem,
                maximumItem
        );

        assertEquals(2, offers.size());
    }

    @Test
    void keepsDifferentPaymentsForSelectedRows() {
        Item firstItem = createItem();
        Item secondItem = createItem();
        Item firstPayment = createItem();
        Item secondPayment = createItem();
        PersistedContainer inventory = new PersistedContainer(18, () -> {});
        inventory.setItem(0, new ItemStack(firstItem, 2));
        inventory.setItem(8, new ItemStack(firstPayment, 3));
        inventory.setItem(9, new ItemStack(secondItem, 4));
        inventory.setItem(17, new ItemStack(secondPayment, 8));
        RandomSource random = mock(RandomSource.class);
        when(random.nextIntBetweenInclusive(1, 2)).thenReturn(2);
        when(random.nextIntBetweenInclusive(1, 4)).thenReturn(4);
        when(random.nextInt(2)).thenReturn(0);

        MerchantOffers offers = CustomerSpawnerBlockEntity.getOffersFromInventory(
                random, inventory, () -> Items.EMERALD);

        assertEquals(2, offers.size());
        assertSame(firstItem, offers.get(0).getItemCostA().item().value());
        assertEquals(2, offers.get(0).getItemCostA().count());
        assertSame(firstPayment, offers.get(0).getResult().getItem());
        assertEquals(3, offers.get(0).getResult().getCount());
        assertSame(secondItem, offers.get(1).getItemCostA().item().value());
        assertEquals(4, offers.get(1).getItemCostA().count());
        assertSame(secondPayment, offers.get(1).getResult().getItem());
        assertEquals(8, offers.get(1).getResult().getCount());
    }

    @Test
    void automaticPaymentOverridesConfiguredCostAndScalesSelectedCount() {
        ItemStack wanted = new ItemStack(Items.APPLE, 5);
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, wanted);
        inventory.setItem(8, new ItemStack(Items.DIAMOND, 9));
        RandomSource random = mock(RandomSource.class);
        when(random.nextIntBetweenInclusive(1, 5)).thenReturn(3);

        try (var economy = mockStatic(Economy.class, CALLS_REAL_METHODS)) {
            economy.when(() -> Economy.calculateItemStackCost(wanted))
                    .thenReturn(new ItemStack(Items.GOLD_NUGGET, 10));

            MerchantOffer offer = CustomerSpawnerBlockEntity.getOffersFromInventory(
                    random, inventory, () -> Items.EMERALD, true).getFirst();

            assertEquals(3, offer.getItemCostA().count());
            assertSame(Items.GOLD_NUGGET, offer.getResult().getItem());
            assertEquals(6, offer.getResult().getCount());
            assertEquals(9, offer.getXp());
        }
    }

    @Test
    void selectingAnItemWithoutAutomaticPriceSkipsItsRow() {
        ItemStack unpriced = new ItemStack(Items.APPLE);
        ItemStack priced = new ItemStack(Items.BREAD);
        PersistedContainer inventory = new PersistedContainer(9, () -> {});
        inventory.setItem(0, unpriced);
        inventory.setItem(1, priced);
        RandomSource random = mock(RandomSource.class);
        when(random.nextInt(2)).thenReturn(0);

        try (var economy = mockStatic(Economy.class, CALLS_REAL_METHODS)) {
            economy.when(() -> Economy.calculateItemStackCost(unpriced)).thenReturn(null);
            economy.when(() -> Economy.calculateItemStackCost(priced))
                    .thenReturn(new ItemStack(Items.EMERALD));

            assertTrue(CustomerSpawnerBlockEntity.getOffersFromInventory(
                    random, inventory, () -> Items.EMERALD, true).isEmpty());
        }
    }

    @Test
    void possibleOffersKeepAllItemsInTheirInventoryRows() {
        PersistedContainer inventory = new PersistedContainer(27, () -> {});
        inventory.setItem(0, new ItemStack(Items.APPLE, 2));
        inventory.setItem(1, new ItemStack(Items.BREAD, 3));
        inventory.setItem(8, new ItemStack(Items.DIAMOND, 5));
        inventory.setItem(18, new ItemStack(Items.COOKIE, 4));

        List<List<MerchantOffer>> rows = CustomerSpawnerBlockEntity.getPossibleOffersFromInventory(
                inventory, () -> Items.EMERALD, false);

        assertEquals(3, rows.size());
        assertEquals(2, rows.get(0).size());
        assertTrue(rows.get(1).isEmpty());
        assertEquals(1, rows.get(2).size());
        assertSame(Items.APPLE, rows.get(0).get(0).getItemCostA().item().value());
        assertEquals(2, rows.get(0).get(0).getItemCostA().count());
        assertSame(Items.BREAD, rows.get(0).get(1).getItemCostA().item().value());
        assertEquals(3, rows.get(0).get(1).getItemCostA().count());
        assertSame(Items.DIAMOND, rows.get(0).get(0).getResult().getItem());
        assertEquals(5, rows.get(0).get(0).getResult().getCount());
        assertSame(Items.COOKIE, rows.get(2).get(0).getItemCostA().item().value());
        assertSame(Items.EMERALD, rows.get(2).get(0).getResult().getItem());
    }

    @Test
    void firstCustomerReservesCounterAndIsAtFrontOfLine() {
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        BlockPos position = new BlockPos(10, 20, 30);
        UUID customerId = UUID.randomUUID();

        UUID result = CustomerSpawnerBlockEntity.tryReserveTargetCounterPosition(
                reservations,
                position,
                customerId,
                ignored -> true
        );

        assertEquals(customerId, result);
        assertEquals(List.of(customerId), reservations.get(position));
    }

    @Test
    void addsNewCustomersToBeginningAndReturnsLastCustomer() {
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        BlockPos position = new BlockPos(10, 20, 30);
        UUID firstCustomerId = UUID.randomUUID();
        UUID secondCustomerId = UUID.randomUUID();
        reservations.put(position, new ArrayList<>(List.of(firstCustomerId)));

        UUID result = CustomerSpawnerBlockEntity.tryReserveTargetCounterPosition(
                reservations,
                position,
                secondCustomerId,
                ignored -> true
        );

        assertEquals(firstCustomerId, result);
        assertEquals(
                List.of(secondCustomerId, firstCustomerId),
                reservations.get(position)
        );
    }

    @Test
    void reservingSameCustomerDoesNotDuplicateIt() {
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        BlockPos position = new BlockPos(10, 20, 30);
        UUID customerId = UUID.randomUUID();
        reservations.put(position, new ArrayList<>(List.of(customerId)));

        CustomerSpawnerBlockEntity.tryReserveTargetCounterPosition(
                reservations,
                position,
                customerId,
                ignored -> true
        );

        assertEquals(List.of(customerId), reservations.get(position));
    }

    @Test
    void removesInvalidCustomersBeforeAddingNewCustomer() {
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        BlockPos position = new BlockPos(10, 20, 30);
        UUID invalidCustomerId = UUID.randomUUID();
        UUID activeCustomerId = UUID.randomUUID();
        UUID newCustomerId = UUID.randomUUID();
        reservations.put(
                position,
                new ArrayList<>(List.of(activeCustomerId, invalidCustomerId))
        );

        UUID result = CustomerSpawnerBlockEntity.tryReserveTargetCounterPosition(
                reservations,
                position,
                newCustomerId,
                id -> !id.equals(invalidCustomerId)
        );

        assertEquals(activeCustomerId, result);
        assertEquals(
                List.of(newCustomerId, activeCustomerId),
                reservations.get(position)
        );
    }

    @Test
    void returnsCustomerBeingFollowed() {
        BlockPos position = new BlockPos(10, 20, 30);
        UUID newestCustomerId = UUID.randomUUID();
        UUID middleCustomerId = UUID.randomUUID();
        UUID counterCustomerId = UUID.randomUUID();
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        reservations.put(
                position,
                new ArrayList<>(List.of(
                        newestCustomerId,
                        middleCustomerId,
                        counterCustomerId
                ))
        );

        assertEquals(
                middleCustomerId,
                CustomerSpawnerBlockEntity
                        .getReservedTargetCounterPositionFollowingCustomerId(
                                reservations,
                                position,
                                newestCustomerId,
                                ignored -> true
                        )
        );
        assertEquals(
                counterCustomerId,
                CustomerSpawnerBlockEntity
                        .getReservedTargetCounterPositionFollowingCustomerId(
                                reservations,
                                position,
                                middleCustomerId,
                                ignored -> true
                        )
        );
    }

    @Test
    void followingCustomerLookupRemovesInactiveReservations() {
        BlockPos position = new BlockPos(10, 20, 30);
        UUID queuedCustomerId = UUID.randomUUID();
        UUID inactiveCustomerId = UUID.randomUUID();
        UUID activeCustomerId = UUID.randomUUID();
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        reservations.put(
                position,
                new ArrayList<>(List.of(
                        queuedCustomerId,
                        inactiveCustomerId,
                        activeCustomerId
                ))
        );

        UUID followingCustomerId = CustomerSpawnerBlockEntity
                .getReservedTargetCounterPositionFollowingCustomerId(
                        reservations,
                        position,
                        queuedCustomerId,
                        id -> !id.equals(inactiveCustomerId)
                );

        assertEquals(activeCustomerId, followingCustomerId);
        assertEquals(
                List.of(queuedCustomerId, activeCustomerId),
                reservations.get(position)
        );
    }

    @Test
    void lastCustomerHasNoCustomerToFollow() {
        BlockPos position = new BlockPos(10, 20, 30);
        UUID customerId = UUID.randomUUID();
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        reservations.put(position, new ArrayList<>(List.of(customerId)));

        assertEquals(
                null,
                CustomerSpawnerBlockEntity
                        .getReservedTargetCounterPositionFollowingCustomerId(
                                reservations,
                                position,
                                customerId,
                                ignored -> true
                        )
        );
    }

    @Test
    void roundTripsReservedTargetCounterPositionQueues() {
        Map<BlockPos, List<UUID>> reservations = Map.of(
                new BlockPos(10, 20, 30),
                List.of(UUID.randomUUID(), UUID.randomUUID()),
                new BlockPos(-5, 70, 12),
                List.of(UUID.randomUUID())
        );

        CompoundTag tag = new CompoundTag();
        DataWriter writer = PersistenceCUtils.writer(tag);
        CustomerSpawnerBlockEntity.saveReservedTargetCounterPositions(writer, reservations);
        DataReader reader = PersistenceCUtils.reader(tag);
        Map<BlockPos, List<UUID>> loaded =
                CustomerSpawnerBlockEntity.loadReservedTargetCounterPositions(reader);

        assertEquals(reservations, loaded);
    }

    @Test
    void appendsPetFoodOfferPaidWithOneOfTheFirstOfferPaymentItem() {
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(
                ItemStackCUtils.createItemCost(new ItemStack(Items.BREAD), 1),
                Optional.empty(),
                new ItemStack(Items.EMERALD, 3),
                1,
                0,
                0
        ));

        assertTrue(CustomerSpawnerBlockEntity.addPetFoodOffer(
                offers,
                new ItemStack(Items.COD, 8),
                new ItemStack(Items.DIAMOND, 3)
        ));

        assertEquals(2, offers.size());
        MerchantOffer petOffer = offers.get(1);
        assertSame(Items.COD, petOffer.getItemCostA().item().value());
        assertEquals(1, petOffer.getItemCostA().count());
        assertSame(Items.DIAMOND, petOffer.getResult().getItem());
        assertEquals(3, petOffer.getResult().getCount());

        MerchantOffers defaultPaymentOffers = new MerchantOffers();
        defaultPaymentOffers.add(offers.getFirst());
        assertTrue(CustomerSpawnerBlockEntity.addPetFoodOffer(
                defaultPaymentOffers,
                new ItemStack(Items.COD),
                ItemStack.EMPTY
        ));
        assertEquals(Items.EMERALD, defaultPaymentOffers.get(1).getResult().getItem());
        assertEquals(1, defaultPaymentOffers.get(1).getResult().getCount());
    }

    @Test
    void automaticPetFoodOfferUsesTheCalculatedAndConvertedCost() {
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(
                ItemStackCUtils.createItemCost(new ItemStack(Items.BREAD), 1),
                Optional.empty(),
                Items.EMERALD.getDefaultInstance(),
                1,
                0,
                0
        ));

        assertTrue(CustomerSpawnerBlockEntity.addPetFoodOffer(
                offers,
                Items.COD.getDefaultInstance(),
                new ItemStack(Items.DIAMOND, 4),
                true,
                ignored -> new ItemStack(Items.GOLD_NUGGET, 3)
        ));

        MerchantOffer petOffer = offers.get(1);
        assertSame(Items.GOLD_NUGGET, petOffer.getResult().getItem());
        assertEquals(3, petOffer.getResult().getCount());
    }

    @Test
    void automaticCostsRemoveConfiguredOfferAndPetFoodCosts() {
        SimpleContainer inventory = new SimpleContainer(CustomerSpawnerLevelSettings.INVENTORY_SIZE);
        inventory.setItem(8, new ItemStack(Items.EMERALD, 2));
        inventory.setItem(
                CustomerSpawnerLevelSettings.PET_FOOD_COST_SLOT,
                new ItemStack(Items.DIAMOND, 3)
        );

        List<ItemStack> removed = CustomerSpawnerBlockEntity.removeCostItems(inventory);

        assertEquals(2, removed.size());
        assertSame(Items.EMERALD, removed.get(0).getItem());
        assertSame(Items.DIAMOND, removed.get(1).getItem());
        assertTrue(inventory.getItem(8).isEmpty());
        assertTrue(inventory.getItem(CustomerSpawnerLevelSettings.PET_FOOD_COST_SLOT).isEmpty());
    }

    @Test
    void roundTripsCustomerPetPairs() {
        UUID firstCustomerId = UUID.randomUUID();
        UUID firstPetId = UUID.randomUUID();
        UUID secondCustomerId = UUID.randomUUID();
        UUID secondPetId = UUID.randomUUID();
        var legacy = new CustomerSpawnerBlockEntity.CustomerPetLink(firstPetId, null);
        var addon = new CustomerSpawnerBlockEntity.CustomerPetLink(secondPetId, new ItemStack(Items.SALMON));

        CompoundTag tag = new CompoundTag();
        DataWriter writer = PersistenceCUtils.writer(tag, RegistryAccess.EMPTY);
        CustomerSpawnerBlockEntity.saveCustomerPets(writer, Map.of(firstCustomerId, legacy, secondCustomerId, addon));
        DataReader reader = PersistenceCUtils.reader(tag, RegistryAccess.EMPTY);

        var loaded = CustomerSpawnerBlockEntity.loadCustomerPets(reader);
        assertEquals(legacy, loaded.get(firstCustomerId));
        assertEquals(secondPetId, loaded.get(secondCustomerId).petId());
        assertSame(Items.SALMON, loaded.get(secondCustomerId).addonFood().getItem());
    }

    @Test
    void identifiesActiveCustomerById() {
        ServerLevel level = mock(ServerLevel.class);
        UUID customerId = UUID.randomUUID();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        when(level.getEntity(customerId)).thenReturn(customer);
        when(customer.isAlive()).thenReturn(true);
        when(customer.getState()).thenReturn(CustomerState.BUYING);

        assertTrue(CustomerVillagerEntity.isActiveCustomer(level, customerId));
    }

    @Test
    void rejectsDoneCustomerById() {
        ServerLevel level = mock(ServerLevel.class);
        UUID customerId = UUID.randomUUID();
        CustomerVillagerEntity customer = mock(CustomerVillagerEntity.class);
        when(level.getEntity(customerId)).thenReturn(customer);
        when(customer.isAlive()).thenReturn(true);
        when(customer.getState()).thenReturn(CustomerState.DONE);

        assertFalse(CustomerVillagerEntity.isActiveCustomer(level, customerId));
    }
    @Test
    void findsOnlyActiveCustomersForClientSnapshots() {
        ServerLevel level = mock(ServerLevel.class);
        UUID activeId = UUID.randomUUID();
        UUID doneId = UUID.randomUUID();
        CustomerVillagerEntity active = mock(CustomerVillagerEntity.class);
        CustomerVillagerEntity done = mock(CustomerVillagerEntity.class);
        when(level.getEntity(activeId)).thenReturn(active);
        when(level.getEntity(doneId)).thenReturn(done);
        when(active.isAlive()).thenReturn(true);
        when(active.getState()).thenReturn(CustomerState.BUYING);
        when(done.isAlive()).thenReturn(true);
        when(done.getState()).thenReturn(CustomerState.DONE);

        List<CustomerVillagerEntity> customers =
                CustomerSpawnerBlockEntity.getActiveCustomers(
                        level,
                        Set.of(activeId, doneId)
                );

        assertEquals(List.of(active), customers);
    }

    @Test
    void findsOnlyPlayersWithinSpawnerViewRange() {
        BlockPos spawnerPos = BlockPos.ZERO;
        UUID nearbyId = UUID.randomUUID();
        UUID boundaryId = UUID.randomUUID();
        UUID distantId = UUID.randomUUID();
        ServerPlayer nearby = mock(ServerPlayer.class);
        ServerPlayer boundary = mock(ServerPlayer.class);
        ServerPlayer distant = mock(ServerPlayer.class);
        when(nearby.getUUID()).thenReturn(nearbyId);
        when(nearby.blockPosition()).thenReturn(new BlockPos(10, 0, 0));
        when(boundary.getUUID()).thenReturn(boundaryId);
        when(boundary.blockPosition()).thenReturn(new BlockPos(64, 0, 0));
        when(distant.getUUID()).thenReturn(distantId);
        when(distant.blockPosition()).thenReturn(new BlockPos(65, 0, 0));

        assertEquals(
                Set.of(nearbyId, boundaryId),
                CustomerSpawnerBlockEntity.getPlayerIdsInRange(
                        spawnerPos,
                        List.of(nearby, boundary, distant),
                        64.0D
                )
        );
    }
    @Test
    void identifiesPlayersEnteringAndLeavingSpawnerViewRange() {
        UUID leavingId = UUID.randomUUID();
        UUID retainedId = UUID.randomUUID();
        UUID enteringId = UUID.randomUUID();

        CustomerSpawnerBlockEntity.PlayerRangeChanges changes =
                CustomerSpawnerBlockEntity.getPlayerRangeChanges(
                        Set.of(leavingId, retainedId),
                        Set.of(retainedId, enteringId)
                );

        assertEquals(Set.of(enteringId), changes.entering());
        assertEquals(Set.of(leavingId), changes.leaving());
    }
    @Test
    void addsTrackedPlayersWhenABossBarIsCreatedAfterRangeTracking() {
        UUID trackedPlayer = UUID.randomUUID();

        Set<UUID> playersToAdd =
                CustomerSpawnerBlockEntity.getPlayerIdsToAddToBossBar(
                        Set.of(),
                        Set.of(trackedPlayer)
                );

        assertEquals(Set.of(trackedPlayer), playersToAdd);
    }

    @Test
    void doesNotReaddPlayersAlreadyAttachedToTheBossBar() {
        UUID attachedPlayer = UUID.randomUUID();

        Set<UUID> playersToAdd =
                CustomerSpawnerBlockEntity.getPlayerIdsToAddToBossBar(
                        Set.of(attachedPlayer),
                        Set.of(attachedPlayer)
                );

        assertEquals(Set.of(), playersToAdd);
    }

    private static MerchantOffers getOffers(
            RandomSource random,
            PersistedContainer inventory,
            Item paymentItem,
            Item maximumItem
    ) {
        return CustomerSpawnerBlockEntity.getOffersFromInventory(
                random,
                inventory,
                () -> paymentItem
        );
    }

    @SuppressWarnings("unchecked")
    private static Item createItem() {
        Item item = mock(Item.class);
        Holder.Reference<Item> holder = mock(Holder.Reference.class);
        when(item.asItem()).thenReturn(item);
        when(item.components()).thenReturn(DataComponentMap.EMPTY);
        when(item.builtInRegistryHolder()).thenReturn(holder);
        when(holder.value()).thenReturn(item);
        return item;
    }
}
