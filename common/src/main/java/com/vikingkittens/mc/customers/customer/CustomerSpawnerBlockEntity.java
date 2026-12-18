package com.vikingkittens.mc.customers.customer;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntToDoubleFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import dev.architectury.networking.NetworkManager;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.appearance.CustomersVillagerAppearances;
import com.vikingkittens.mc.customers.common.ContainerUtils;
import com.vikingkittens.mc.customers.common.SearchUtils;
import com.vikingkittens.mc.customers.compatability.ComponentCUtils;
import com.vikingkittens.mc.customers.compatability.CustomersServices;
import com.vikingkittens.mc.customers.compatability.ItemStackCUtils;
import com.vikingkittens.mc.customers.compatability.LevelCUtils;
import com.vikingkittens.mc.customers.compatability.PlayerCUtils;
import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;
import com.vikingkittens.mc.customers.compatability.persistence.PersistenceCUtils;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsBlockEntity;
import com.vikingkittens.mc.customers.customer.pets.CustomerPet;
import com.vikingkittens.mc.customers.economy.Economy;
import com.vikingkittens.mc.customers.economy.EconomyCost;
import com.vikingkittens.mc.customers.effects.ServingStreakEffect;

public class CustomerSpawnerBlockEntity extends BlockEntity implements MenuProvider, Nameable {
    static final int CURRENT_DATA_VERSION = 3;
    public static final int MAX_LEVELS = 8;
    static final int MIN_MAX_CUSTOMERS = 1;
    static final int MAX_MAX_CUSTOMERS = 99;
    static final String TAG_DATA_VERSION = "data_version";
    static final String TAG_MAX_CUSTOMERS = "maxCustomers";
    private static final String TAG_CUSTOM_NAME = "CustomName";
    private static final String TAG_LEVEL_SETTINGS = "levelSettings";
    private static final String TAG_CUSTOMER_PETS = "customerPets";
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int INVENTORY_ROW_SIZE = 9;
    private static final int SPAWN_CHECK_MAX_TICKS = 4;
    private static final int RESERVATION_CLEANUP_LOAD_GRACE_TICKS = 20 * 30;
    private static final double PLAYER_VIEW_RANGE = 64.0D;
    @Nullable
    private Component customName;
    @Nullable
    private ResourceLocation icon;
    @Nullable
    private ResourceLocation presetId;

    static Item getPaymentItem() {
        return Items.EMERALD;
    }

    static Item getMaxCustomersItem() {
        return Items.REDSTONE;
    }

    static MerchantOffers getOffersFromInventory(
            RandomSource random,
            Container inventory,
            Supplier<Item> defaultPaymentItem,
            boolean automaticCost
    ) {
        MerchantOffers offers = new MerchantOffers();
        List<List<MerchantOffer>> rowOffers = getPossibleOffersFromInventory(
                inventory, defaultPaymentItem, automaticCost);
        List<Integer> rowsWithItems = new ArrayList<>();
        for (int row = 0; row < rowOffers.size(); row++) {
            if (!rowOffers.get(row).isEmpty()) {
                rowsWithItems.add(row);
            }
        }
        int numItemsToBuy = rowsWithItems.size() > 1 ? random.nextIntBetweenInclusive(1, rowsWithItems.size()) : rowsWithItems.size();
        while (numItemsToBuy > 0) {
            int rowNum = random.nextInt(rowsWithItems.size());
            int row = rowsWithItems.get(rowNum);

            List<MerchantOffer> candidates = rowOffers.get(row);
            int itemNum = candidates.size() > 1 ? random.nextInt(candidates.size()) : 0;
            MerchantOffer candidate = candidates.get(itemNum);
            ItemStack itemStack = candidate.getBaseCostA();
            int count = itemStack.getCount() > 1 ? random.nextIntBetweenInclusive(1, itemStack.getCount()) : 1;
            ItemStack paymentStack = EconomyCost.scale(itemStack, count, candidate.getResult());
            if (paymentStack.isEmpty()) {
                rowsWithItems.remove(rowNum);
                numItemsToBuy--;
                continue;
            }
            offers.add(new MerchantOffer(
                    ItemStackCUtils.createItemCost(itemStack, count),
                    Optional.empty(),
                    paymentStack,
                    candidate.getMaxUses(),
                    candidate.getXp(),
                    candidate.getPriceMultiplier()
            ));

            rowsWithItems.remove(rowNum);
            numItemsToBuy--;
        }

        return offers;
    }

    /**
     * Resolves every item in each complete offer row using its full configured count.
     * Rows without items remain empty. An item without an automatic price has an
     * empty result so random selection can retain its existing skip behavior.
     */
    public static List<List<MerchantOffer>> getPossibleOffersFromInventory(
            Container inventory,
            Supplier<Item> defaultPaymentItem,
            boolean automaticCost
    ) {
        int offerInventorySize = Math.min(
                inventory.getContainerSize(),
                CustomerSpawnerLevelSettings.OFFER_INVENTORY_SIZE
        );
        int numRows = offerInventorySize / INVENTORY_ROW_SIZE;
        List<List<MerchantOffer>> rows = new ArrayList<>(numRows);
        for (int row = 0; row < numRows; row++) {
            ItemStack rowCost = new ItemStack(defaultPaymentItem.get());
            ItemStack configuredCost = inventory.getItem(row * INVENTORY_ROW_SIZE + INVENTORY_ROW_SIZE - 1);
            if (!configuredCost.isEmpty()) {
                rowCost = configuredCost.copy();
            }
            List<MerchantOffer> candidates = new ArrayList<>();
            for (int column = 0; column < INVENTORY_ROW_SIZE - 1; column++) {
                ItemStack itemStack = inventory.getItem(row * INVENTORY_ROW_SIZE + column);
                if (itemStack.isEmpty()) {
                    continue;
                }
                ItemStack fullCost = automaticCost ? Economy.calculateItemStackCost(itemStack) : rowCost;
                candidates.add(new MerchantOffer(
                        ItemStackCUtils.createItemCost(itemStack, itemStack.getCount()),
                        Optional.empty(),
                        fullCost == null ? ItemStack.EMPTY : fullCost.copy(),
                        1,
                        rowCost.getCount(),
                        0
                ));
            }
            rows.add(candidates);
        }
        return rows;
    }

    static MerchantOffers getOffersFromInventory(
            RandomSource random,
            Container inventory,
            Supplier<Item> defaultPaymentItem
    ) {
        return getOffersFromInventory(random, inventory, defaultPaymentItem, false);
    }

    static MerchantOffers getOffersFromInventory(
            RandomSource random,
            Container inventory
    ) {
        return getOffersFromInventory(
                random,
                inventory,
                CustomerSpawnerBlockEntity::getPaymentItem,
                false
        );
    }

    static boolean addPetFoodOffer(MerchantOffers offers, ItemStack petFood, ItemStack payment) {
        return addPetFoodOffer(offers, petFood, payment, false, ignored -> null);
    }

    public static boolean addPetFoodOffer(
            MerchantOffers offers,
            ItemStack petFood,
            ItemStack payment,
            boolean automaticCost,
            Function<ItemStack, ItemStack> costCalculator
    ) {
        if (offers.isEmpty() || petFood.isEmpty()) {
            return false;
        }
        ItemStack paymentStack = automaticCost
                ? costCalculator.apply(petFood)
                : payment.isEmpty() ? new ItemStack(getPaymentItem()) : payment.copy();
        if (paymentStack == null || paymentStack.isEmpty()) {
            return false;
        }
        offers.add(new MerchantOffer(
                ItemStackCUtils.createItemCost(petFood, 1),
                Optional.empty(),
                paymentStack.copy(),
                1,
                0,
                0
        ));
        return true;
    }

    public static final String NAME = "customer_spawner_block_entity";

    private boolean ticksDisabled = false;
    private long ticksSinceTicksDisabledCheck = 0;

    private boolean needsUpdate = true;
    private long updateDelayTicks = 0;
    private final List<CustomerSpawnerLevelSettings> levelSettings = new ArrayList<>();
    private long spawnCheckTicks = 0;
    private boolean isSpawning = false;
    private final Set<UUID> customerIds = new HashSet<>();
    private final Map<BlockPos, List<UUID>> reservedTargetCounterPositions = new HashMap<>();
    private final CustomerCounterCache counterCache = new CustomerCounterCache();
    private int reservationCleanupLoadTicks;
    private ServerBossEvent progressBar;
    private CustomerLeaderboardBlockEntity activeLevelLeaderboard;
    private long activeLevelLeaderboardCacheRevision = Long.MIN_VALUE;
    private int activeLevelLeaderboardMaxDistance = Integer.MIN_VALUE;
    private final Set<UUID> playerIds = new HashSet<>();
    private Boolean lastShouldSpawn;
    private long ticksSinceUpdateSpawned = 0;
    private long ticksSinceUpdatePlayers = 0;
    private final Map<UUID, CustomerPetLink> customerPets = new HashMap<>();
    private boolean needsCustomerPetGoalSetup;
    private int totalCustomers = 0;
    private int numCustomersServed = 0;
    private int totalItemsWanted = 0;
    private int numCustomersGaveUp = 0;
    private float streakScore;
    private final CustomerItemScores itemsServed =
            new CustomerItemScores();
    private final CustomerItemScores itemsCrafted =
            new CustomerItemScores();

    public List<List<MerchantOffer>> getPossibleOffers() {
        return getPossibleOffersFromInventory(
                getActiveLevelSettings().getInventory(),
                CustomerSpawnerBlockEntity::getPaymentItem,
                getActiveLevelSettings().isAutoCost()
        );
    }

    /**
     * Assigns crafted items to active customers tracked by this spawner.
     *
     * @param player player who crafted the items
     * @param stack items available for assignment
     * @return null when fully assigned, an unassigned remainder when partially
     *         assigned, or the original stack when nothing matched
     */
    public @Nullable ItemStack tryAssignCraftedItem(
            Player player,
            ItemStack stack
    ) {
        return tryAssignCraftedItem(player.getUUID(), stack);
    }

    /**
     * Assigns crafted items to active customers and credits the supplied
     * crafting-player UUID, including when that player is offline.
     *
     * @param playerId player who crafted the items
     * @param stack items available for assignment
     * @return null when fully assigned, an unassigned remainder when partially
     *         assigned, or the original stack when nothing matched
     */
    public @Nullable ItemStack tryAssignCraftedItem(
            @Nullable UUID playerId,
            ItemStack stack
    ) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return stack;
        }
        return tryAssignCraftedItem(
                getActiveCustomers(serverLevel, customerIds),
                itemsCrafted,
                playerId,
                stack
        );
    }

    /**
     * Returns how many items active customers could accept without changing
     * customer assignments or player scores.
     *
     * @param stack items being considered
     * @return number of items that could be assigned
     */
    public int getAssignableCraftedItemCount(ItemStack stack) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        return getAssignableCraftedItemCount(
                getActiveCustomers(serverLevel, customerIds),
                stack
        );
    }

    /**
     * Reserves items for active customers without changing crafted scores.
     *
     * @param stack items being reserved
     * @return null when fully reserved, otherwise the unreserved remainder
     */
    public @Nullable ItemStack tryReserveCraftedItem(ItemStack stack) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return stack;
        }
        return tryReserveCraftedItem(
                getActiveCustomers(serverLevel, customerIds),
                stack
        );
    }

    public int releaseCraftedItemAssignment(ItemStack stack) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        return releaseCraftedItemAssignment(
                getActiveCustomers(serverLevel, customerIds),
                stack
        );
    }
    /**
     * Calculates assignable demand across customers without changing state.
     *
     * @param customers active customers eligible for assignment
     * @param stack items being considered
     * @return number of items that could be assigned
     */
    static int getAssignableCraftedItemCount(
            List<CustomerVillagerEntity> customers,
            ItemStack stack
    ) {
        int assignableCount = 0;
        for (CustomerVillagerEntity customer : customers) {
            int remainingCount = stack.getCount() - assignableCount;
            if (remainingCount == 0) {
                break;
            }
            ItemStack remaining = stack.copy();
            remaining.setCount(remainingCount);
            assignableCount +=
                    customer.getAssignableCraftedItemCount(remaining);
        }
        return assignableCount;
    }

    /**
     * Reserves a crafted stack across customers without changing player scores.
     *
     * @param customers active customers eligible for reservation
     * @param stack crafted items being reserved
     * @return null when fully reserved, otherwise the unreserved remainder
     */
    static @Nullable ItemStack tryReserveCraftedItem(
            List<CustomerVillagerEntity> customers,
            ItemStack stack
    ) {
        ItemStack remainder = stack;
        for (CustomerVillagerEntity customer : customers) {
            remainder = customer.tryAssignCraftedOffer(remainder);
            if (remainder == null) {
                break;
            }
        }
        return remainder;
    }

    static int releaseCraftedItemAssignment(
            List<CustomerVillagerEntity> customers,
            ItemStack stack
    ) {
        int releasedCount = 0;
        for (CustomerVillagerEntity customer : customers) {
            int remainingCount = stack.getCount() - releasedCount;
            if (remainingCount == 0) {
                break;
            }
            ItemStack remaining = stack.copy();
            remaining.setCount(remainingCount);
            releasedCount +=
                    customer.releaseCraftedOfferAssignment(remaining);
        }
        return releasedCount;
    }
    /**
     * Assigns a crafted stack across customers and records the number of item
     * units assigned to the crafting player.
     *
     * @param customers active customers eligible for assignment
     * @param craftedScores crafted item scores
     * @param playerId crafting player, or null for automation
     * @param stack items available for assignment
     * @return null when fully assigned, an unassigned remainder when partially
     *         assigned, or the original stack when nothing matched
     */
    static @Nullable ItemStack tryAssignCraftedItem(
            List<CustomerVillagerEntity> customers,
            CustomerItemScores craftedScores,
            @Nullable UUID playerId,
            ItemStack stack
    ) {
        ItemStack remainder = stack;
        int assignedCount = 0;
        for (CustomerVillagerEntity customer : customers) {
            int countBefore = remainder.getCount();
            ItemStack nextRemainder =
                    customer.tryAssignCraftedOffer(remainder);
            int countAfter =
                    nextRemainder == null ? 0 : nextRemainder.getCount();
            assignedCount += countBefore - countAfter;
            if (nextRemainder == null) {
                remainder = null;
                break;
            }
            remainder = nextRemainder;
        }
        if (assignedCount > 0) {
            craftedScores.add(playerId, assignedCount);
        }
        return remainder;
    }

    public CustomerSpawnerBlockEntity(BlockPos pos, BlockState blockState) {
        this(CustomerSpawner.CUSTOMER_SPAWNER_ENTITY.get(), pos, blockState);
    }

    CustomerSpawnerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        levelSettings.add(createLevelSettings());
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
    }

    private CustomerSpawnerLevelSettings createLevelSettings() {
        return new CustomerSpawnerLevelSettings(
                CustomersServices.config().defaultMaxCustomers(),
                this::setChanged,
                player -> Container.stillValidBlockEntity(this, player)
        );
    }

    public CustomerSpawnerLevelSettings getLevelSettings(int levelIndex) {
        if (levelIndex < 0 || levelIndex >= MAX_LEVELS) {
            throw new IllegalArgumentException("Customer spawner level index must be between 0 and 7");
        }
        while (levelSettings.size() <= levelIndex) {
            levelSettings.add(createLevelSettings());
        }
        return levelSettings.get(levelIndex);
    }

    int getLevelSettingsCount() {
        return levelSettings.size();
    }

    void resetLevelSettings(int count) {
        levelSettings.clear();
        for (int index = 0; index < Math.min(Math.max(count, 1), MAX_LEVELS); index++) {
            levelSettings.add(createLevelSettings());
        }
        setChanged();
    }

    private CustomerSpawnerLevelSettings getActiveLevelSettings() {
        return getLevelSettings(getActiveLevel());
    }

    public int getActiveLevel() {
        CustomerLeaderboardBlockEntity leaderboard = getActiveLevelLeaderboard();
        List<Integer> configuredLevelIndexes = getConfiguredLevelIndexes();
        if (leaderboard == null || playerIds.isEmpty() || configuredLevelIndexes.isEmpty()) {
            return 0;
        }
        CustomerSpawnerMode spawnerMode = getBlockState().getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);
        return getLowestActiveLevel(playerIds, playerId -> getFirstUnfinishedLevel(
                configuredLevelIndexes,
                levelIndex -> leaderboard.getScore(worldPosition, spawnerMode, levelIndex + 1, playerId),
                this::getLevelRequiredScore
        ));
    }

    private List<Integer> getConfiguredLevelIndexes() {
        List<Integer> configuredLevelIndexes = new ArrayList<>();
        for (int levelIndex = 0; levelIndex < levelSettings.size(); levelIndex++) {
            if (ContainerUtils.hasItems(levelSettings.get(levelIndex).getInventory())) {
                configuredLevelIndexes.add(levelIndex);
            }
        }
        return configuredLevelIndexes;
    }

    float getLevelRequiredScore(int levelIndex) {
        return getLevelSettings(levelIndex).getRequiredStars() / 5.0F;
    }

    private CustomerLeaderboardBlockEntity getActiveLevelLeaderboard() {
        return getActiveLevelLeaderboard(
                CustomersServices.config().maxLeaderboardDistance()
        );
    }

    CustomerLeaderboardBlockEntity getActiveLevelLeaderboard(
            int maxDistance
    ) {
        long revision = CustomerLeaderboardCache.getRevision();
        if (activeLevelLeaderboardCacheRevision != revision
                || activeLevelLeaderboardMaxDistance != maxDistance) {
            activeLevelLeaderboard = CustomerLeaderboardBlockEntity.findClosest(
                    level,
                    worldPosition,
                    maxDistance
            );
            activeLevelLeaderboardCacheRevision = revision;
            activeLevelLeaderboardMaxDistance = maxDistance;
        }
        return activeLevelLeaderboard;
    }

    static int getLowestActiveLevel(Collection<UUID> playerIds, Function<UUID, Integer> getPlayerActiveLevel) {
        return playerIds.stream().mapToInt(getPlayerActiveLevel::apply).min().orElse(0);
    }

    static int getFirstUnfinishedLevel(
            List<Integer> configuredLevelIndexes,
            IntToDoubleFunction getScore,
            IntToDoubleFunction getRequiredScore
    ) {
        for (int levelIndex : configuredLevelIndexes) {
            if (getScore.applyAsDouble(levelIndex) < getRequiredScore.applyAsDouble(levelIndex)) {
                return levelIndex;
            }
        }
        return configuredLevelIndexes.isEmpty() ? 0 : configuredLevelIndexes.getLast();
    }

    public boolean shouldConfirmBreak() {
        return levelSettings.stream()
                .map(CustomerSpawnerLevelSettings::getInventory)
                .anyMatch(ContainerUtils::hasItems);
    }

    static int clampMaxCustomers(int value) {
        return Mth.clamp(
                value,
                MIN_MAX_CUSTOMERS,
                MAX_MAX_CUSTOMERS
        );
    }

    public int getMaxCustomers() {
        return getActiveLevelSettings().getMaxCustomers();
    }

    public void setMaxCustomers(int maxCustomers) {
        getActiveLevelSettings().setMaxCustomers(maxCustomers);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (customName != null) {
            tag.putString(TAG_CUSTOM_NAME, Component.Serializer.toJson(customName, registries));
        }
        writeSpawnerData(PersistenceCUtils.writer(tag, registries));
    }
    void writeSpawnerData(DataWriter output) {
        output.putInt(TAG_DATA_VERSION, CURRENT_DATA_VERSION);
        if (icon != null) output.putString("icon", icon.toString());
        if (presetId != null) output.putString("presetId", presetId.toString());
        for (CustomerSpawnerLevelSettings settings : levelSettings) {
            settings.write(output.addChild(TAG_LEVEL_SETTINGS));
        }
        try {
            output.putUuids("customers", customerIds);
        } catch (Throwable t) {
            LOGGER.error("Failed to save customers", t);
        }
        saveCustomerPets(output, customerPets);
        saveReservedTargetCounterPositions(output, reservedTargetCounterPositions);
        output.putInt("scoreboardTotalCustomers", totalCustomers);
        output.putInt("scoreboardCustomersServed", numCustomersServed);
        output.putInt("scoreboardItemsWanted", totalItemsWanted);
        output.putInt("scoreboardCustomersGaveUp", numCustomersGaveUp);
        output.putFloat("streakScore", getStreakScore());
        itemsServed.write(output.child("scoreboardItemsServed"));
        itemsCrafted.write(output.child("scoreboardItemsCrafted"));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING)
                ? BlockEntity.parseCustomNameSafe(tag.getString(TAG_CUSTOM_NAME), registries)
                : null;
        DataReader input = PersistenceCUtils.reader(tag, registries);
        boolean hasLegacyInventory = tag.contains("inventory");
        boolean usesLegacyLevelData =
                input.getInt(TAG_DATA_VERSION).orElse(0) < CURRENT_DATA_VERSION || hasLegacyInventory;
        if (hasLegacyInventory) {
            try {
                getLevelSettings(0).getPersistedInventory().deserializeNBT(registries, tag.getCompound("inventory"));
            } catch (Throwable t) {
                LOGGER.error("Failed to load inventory because of error", t);
            }
        }
        readSpawnerData(input, usesLegacyLevelData);
    }

    void readSpawnerData(DataReader input) {
        readSpawnerData(
                input,
                input.getInt(TAG_DATA_VERSION).orElse(0) < CURRENT_DATA_VERSION
        );
    }

    private void readSpawnerData(DataReader input, boolean usesLegacyLevelData) {
        icon = input.getString("icon").map(ResourceLocation::tryParse).orElse(null);
        presetId = input.getString("presetId").map(ResourceLocation::tryParse).orElse(null);
        int loadedDataVersion =
                input.getInt(TAG_DATA_VERSION).orElse(0);
        if (usesLegacyLevelData) {
            readLegacyLevelSettings(
                    input,
                    loadedDataVersion,
                    getLevelSettings(0),
                    CustomersServices.config().defaultMaxCustomers()
            );
        } else {
            levelSettings.clear();
            input.getChildren(TAG_LEVEL_SETTINGS).stream()
                    .limit(MAX_LEVELS)
                    .forEach(levelInput -> {
                        CustomerSpawnerLevelSettings settings = createLevelSettings();
                        settings.read(levelInput);
                        levelSettings.add(settings);
                    });
            if (levelSettings.isEmpty()) {
                levelSettings.add(createLevelSettings());
            }
        }
        try {
            customerIds.clear();
            input.getUuids("customers").forEach(uuid -> {
                try {
                    customerIds.add(uuid);
                } catch (Throwable t) {
                    LOGGER.warn("Failed to load one of the customers because of error", t);
                }
            });
        } catch (Throwable t) {
            LOGGER.error("Failed to load customers because of error", t);
        }
        customerPets.clear();
        customerPets.putAll(loadCustomerPets(input));
        needsCustomerPetGoalSetup = !customerPets.isEmpty();
        reservedTargetCounterPositions.clear();
        reservedTargetCounterPositions.putAll(loadReservedTargetCounterPositions(input));
        totalCustomers = input.getInt("scoreboardTotalCustomers").orElse(0);
        numCustomersServed = input.getInt("scoreboardCustomersServed").orElse(0);
        totalItemsWanted = input.getInt("scoreboardItemsWanted").orElse(0);
        numCustomersGaveUp = input.getInt("scoreboardCustomersGaveUp").orElse(0);
        streakScore = CustomersServices.config().servedStreakEnabled()
                ? ServingStreakEffect.scoreAfter(input.getFloat("streakScore").orElse(0.0F), 0.0D)
                : 0.0F;
        itemsServed.read(input.childOrEmpty("scoreboardItemsServed"));
        itemsCrafted.read(input.childOrEmpty("scoreboardItemsCrafted"));
    }

    static void readLegacyLevelSettings(
            DataReader input,
            int loadedDataVersion,
            CustomerSpawnerLevelSettings settings,
            int defaultMaxCustomers
    ) {
        settings.setMaxCustomers(
                input.getInt(TAG_MAX_CUSTOMERS).orElse(defaultMaxCustomers)
        );
        settings.getAppearanceSettings().read(input);
        if (loadedDataVersion <= 0) {
            InventoryDataMigrationResult result = migrateVersion0Inventory(
                    settings.getInventory(),
                    getPaymentItem(),
                    getMaxCustomersItem(),
                    settings.getMaxCustomers()
            );
            settings.setMaxCustomers(result.maxCustomers());
        }
    }

    static InventoryDataMigrationResult migrateVersion0Inventory(
            Container inventory,
            Item paymentItem,
            Item maxCustomersItem,
            int fallbackMaxCustomers
    ) {
        int maxCustomers = clampMaxCustomers(fallbackMaxCustomers);
        boolean maxCustomersFound = false;
        boolean changed = false;

        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(maxCustomersItem)) {
                if (!maxCustomersFound) {
                    maxCustomers = clampMaxCustomers(stack.getCount());
                    maxCustomersFound = true;
                }
                inventory.setItem(slot, ItemStack.EMPTY);
                changed = true;
            }
        }

        int rowCount = inventory.getContainerSize() / INVENTORY_ROW_SIZE;
        for (int row = 0; row < rowCount; row++) {
            int rowStart = row * INVENTORY_ROW_SIZE;
            int costSlot = rowStart + INVENTORY_ROW_SIZE - 1;
            if (inventory.getItem(costSlot).is(paymentItem)) {
                continue;
            }
            for (int slot = rowStart; slot < costSlot; slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(paymentItem)) {
                    ItemStack previousCost =
                            inventory.getItem(costSlot).copy();
                    inventory.setItem(costSlot, stack.copy());
                    inventory.setItem(slot, previousCost);
                    changed = true;
                    break;
                }
            }
        }

        return new InventoryDataMigrationResult(maxCustomers, changed);
    }

    record InventoryDataMigrationResult(
            int maxCustomers,
            boolean changed
    ) {}
    static void saveReservedTargetCounterPositions(
            DataWriter output,
            Map<BlockPos, List<UUID>> reservations
    ) {
        reservations.forEach((position, customerIds) -> {
            DataWriter reservationOutput = output.addChild("reservedTargetCounterPositions");
            reservationOutput.putBlockPos("targetPosition", position);
            reservationOutput.putUuids("customerIds", customerIds);
        });
    }
    static Map<BlockPos, List<UUID>> loadReservedTargetCounterPositions(DataReader input) {
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        for (DataReader reservationInput : input.getChildren("reservedTargetCounterPositions")) {
            List<UUID> customerIds = new ArrayList<>(reservationInput.getUuids("customerIds"));
            reservationInput.getBlockPos("targetPosition").ifPresent(position ->
                    reservations.put(position, customerIds)
            );
        }
        return reservations;
    }

    static void saveCustomerPets(
            DataWriter output,
            Map<UUID, CustomerPetLink> customerPets
    ) {
        customerPets.forEach((customerId, pet) -> {
            DataWriter petOutput = output.addChild(TAG_CUSTOMER_PETS);
            petOutput.putUuid("customerId", customerId);
            petOutput.putUuid("petId", pet.petId());
            if (pet.addonFood() != null) {
                petOutput.putItemStacks("addonFood", List.of(pet.addonFood()));
            }
        });
    }

    static Map<UUID, CustomerPetLink> loadCustomerPets(DataReader input) {
        Map<UUID, CustomerPetLink> loadedCustomerPets = new HashMap<>();
        for (DataReader petInput : input.getChildren(TAG_CUSTOMER_PETS)) {
            Optional<UUID> customerId = petInput.getUuid("customerId");
            Optional<UUID> petId = petInput.getUuid("petId");
            if (customerId.isPresent() && petId.isPresent()) {
                List<ItemStack> food = petInput.getItemStacks("addonFood", 1);
                loadedCustomerPets.put(customerId.get(), new CustomerPetLink(
                        petId.get(), food.isEmpty() ? null : food.getFirst()));
            }
        }
        return loadedCustomerPets;
    }

    record CustomerPetLink(UUID petId, @Nullable ItemStack addonFood) {}

    public UUID tryReserveTargetCounterPosition(BlockPos targetPosition, UUID customerId) {
        UUID counterCustomerId = tryReserveTargetCounterPosition(
                reservedTargetCounterPositions,
                targetPosition,
                customerId,
                this::isActiveCustomer
        );
        setChanged();
        return counterCustomerId;
    }

    static UUID tryReserveTargetCounterPosition(
            Map<BlockPos, List<UUID>> reservations,
            BlockPos targetPosition,
            UUID customerId,
            Predicate<UUID> activeCustomer
    ) {
        List<UUID> customerIds = reservations.computeIfAbsent(
                targetPosition,
                ignored -> new ArrayList<>()
        );
        customerIds.removeIf(id -> !activeCustomer.test(id));
        if (!customerIds.contains(customerId)) {
            customerIds.add(0, customerId);
        }
        return customerIds.get(customerIds.size() - 1);
    }

    public UUID getReservedTargetCounterPositionFollowingCustomerId(
            BlockPos targetPosition,
            UUID customerId
    ) {
        UUID followingCustomerId = getReservedTargetCounterPositionFollowingCustomerId(
                reservedTargetCounterPositions,
                targetPosition,
                customerId,
                this::isActiveCustomer
        );
        setChanged();
        return followingCustomerId;
    }

    static UUID getReservedTargetCounterPositionFollowingCustomerId(
            Map<BlockPos, List<UUID>> reservations,
            BlockPos targetPosition,
            UUID customerId,
            Predicate<UUID> activeCustomer
    ) {
        List<UUID> customerIds = reservations.get(targetPosition);
        if (customerIds == null) {
            return null;
        }
        customerIds.removeIf(id -> !activeCustomer.test(id));
        if (customerIds.isEmpty()) {
            reservations.remove(targetPosition);
            return null;
        }
        int customerIndex = customerIds.indexOf(customerId);
        if (customerIndex < 0 || customerIndex == customerIds.size() - 1) {
            return null;
        }
        return customerIds.get(customerIndex + 1);
    }

    public Map<BlockPos, List<UUID>> getReservedTargetCounterPositions() {
        boolean removed = false;
        Iterator<Map.Entry<BlockPos, List<UUID>>> iterator =
                reservedTargetCounterPositions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, List<UUID>> entry = iterator.next();
            if (entry.getValue().removeIf(id -> !isActiveCustomer(id))) {
                removed = true;
            }
            if (entry.getValue().isEmpty()) {
                iterator.remove();
                removed = true;
            }
        }
        if (removed) {
            setChanged();
        }
        Map<BlockPos, List<UUID>> reservations = new HashMap<>();
        reservedTargetCounterPositions.forEach((position, customerIds) ->
                reservations.put(position, List.copyOf(customerIds))
        );
        return Map.copyOf(reservations);
    }

    public List<BlockPos> getCounterPositions(BlockState counterState, int maxDistance, Block spawnerBlock) {
        return counterCache.getPositions(level, worldPosition, counterState, maxDistance, spawnerBlock);
    }

    void invalidateCounterPositions() {
        counterCache.invalidate();
    }

    private boolean isActiveCustomer(UUID customerId) {
        if (
                reservationCleanupLoadTicks < RESERVATION_CLEANUP_LOAD_GRACE_TICKS &&
                level instanceof ServerLevel serverLevel &&
                serverLevel.getEntity(customerId) == null
        ) {
            return true;
        }
        return CustomerVillagerEntity.isActiveCustomer(level, customerId);
    }
    @Override
    public Component getName() {
        return customName == null
                ? Component.translatable("block.customers.customer_spawner_block")
                : customName;
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    @Override
    public @Nullable Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component customName) {
        this.customName = customName;
        setChanged();
    }

    public @Nullable ResourceLocation getIcon() {
        return icon;
    }

    public @Nullable ResourceLocation getPresetId() {
        return presetId;
    }

    public void setPresetId(@Nullable ResourceLocation presetId) {
        this.presetId = presetId;
        setChanged();
    }

    public void setIcon(@Nullable ResourceLocation icon) {
        this.icon = icon;
        setChanged();
        if (level != null && !LevelCUtils.isClientSide(level)) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void beforeRemove() {
        for (CustomerSpawnerLevelSettings settings : levelSettings) {
            settings.dropUnlocked(level, worldPosition);
        }

        for (UUID uuid : customerIds) {
            Entity customerEntity = ((ServerLevel)level).getEntity(uuid);
            if (customerEntity instanceof CustomerVillagerEntity) {
                customerEntity.discard();
            }
        }
        for (UUID customerId : new ArrayList<>(customerPets.keySet())) {
            discardCustomerPet(customerId);
        }
        customerIds.clear();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        enforceAutomaticCostInventory(0);
        return new CustomerSpawnerBlockMenu(
                containerId,
                playerInventory,
                getActiveLevelSettings().getInventory(),
                this
        );
    }

    static BlockState updateState(Level level, BlockPos pos, BlockState currentState) {
        CustomerSpawnerMode spawnerMode = currentState.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);

        boolean wasDisabled = currentState.getValue(CustomerSpawnerBlock.STATE_DISABLED);
        boolean wasPowered = currentState.getValue(CustomerSpawnerBlock.STATE_POWERED);
        boolean powered = level.hasNeighborSignal(pos);
        boolean disabled;
        if (spawnerMode == CustomerSpawnerMode.MANUAL) {
            disabled = !powered || wasPowered;
        } else {
            disabled = powered;
        }

        return currentState
                .setValue(CustomerSpawnerBlock.STATE_DISABLED, disabled)
                .setValue(CustomerSpawnerBlock.STATE_POWERED, powered);
    }

    void updateState() {
        boolean wasDisabled = getBlockState().getValue(CustomerSpawnerBlock.STATE_DISABLED);

        BlockState newState = updateState(getLevel(), getBlockPos(), getBlockState());
        level.setBlock(getBlockPos(), newState, Block.UPDATE_ALL);

        if (
                newState.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE) == CustomerSpawnerMode.MANUAL &&
                newState.getValue(CustomerSpawnerBlock.STATE_DISABLED) != wasDisabled
        ) {
            needsUpdate = true;
            updateDelayTicks = 2;
        }
    }

    static BlockState cycleSpawnMode(Level level, BlockPos pos, BlockState currentState) {
        CustomerSpawnerMode spawnerMode = currentState.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);

        CustomerSpawnerMode nextSpawnerMode = switch (spawnerMode) {
            case CONTINUOUS -> CustomerSpawnerMode.DAY;
            case DAY -> CustomerSpawnerMode.NIGHT;
            case NIGHT -> CustomerSpawnerMode.BREAKFAST;
            case BREAKFAST -> CustomerSpawnerMode.LUNCH;
            case LUNCH -> CustomerSpawnerMode.DINNER;
            case DINNER -> CustomerSpawnerMode.MANUAL;
            case MANUAL -> CustomerSpawnerMode.CONTINUOUS;
        };
        BlockState newState = updateState(
                level,
                pos,
                currentState.setValue(CustomerSpawnerBlock.STATE_SPAWN_MODE, nextSpawnerMode)
        );
        return newState;
    }

    void cycleSpawnMode() {
        BlockState newState = cycleSpawnMode(getLevel(), getBlockPos(), getBlockState());

        level.setBlock(getBlockPos(), newState, Block.UPDATE_ALL);
    }

    public CustomerSpawnerMode getSpawnerMode() {
        return getBlockState().getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);
    }

    public void setSpawnerMode(CustomerSpawnerMode spawnerMode) {
        BlockState newState = updateState(getLevel(), getBlockPos(), getBlockState().setValue(CustomerSpawnerBlock.STATE_SPAWN_MODE, spawnerMode));
        level.setBlock(getBlockPos(), newState, Block.UPDATE_ALL);
        setChanged();
    }

    public Set<UUID> getCustomerIds() {
        return customerIds;
    }

    public List<CustomerVillagerEntity> getActiveCustomers() {
        return level instanceof ServerLevel serverLevel
                ? getActiveCustomers(serverLevel, customerIds)
                : List.of();
    }

    public void scoreboardAddItemsCrafted(
            @Nullable UUID playerId,
            int count
    ) {
        itemsCrafted.add(playerId, count);
        if (playerId != null && count > 0) {
            refreshStreakEffects();
        }
        setChanged();
    }

    public List<ResourceLocation> getEnabledAppearanceIds() {
        return getActiveLevelSettings().getEnabledAppearanceIds();
    }

    public void setEnabledAppearanceIds(
            Collection<ResourceLocation> appearanceIds
    ) {
        getActiveLevelSettings().setEnabledAppearanceIds(appearanceIds);
    }

    boolean usesAutomaticCost(CustomerSpawnerLevelSettings settings) {
        return Economy.isEnabled() && (Economy.forceAutoCost() || settings.isAutoCost());
    }

    void setAutoCost(int levelIndex, boolean autoCost) {
        CustomerSpawnerLevelSettings settings = getLevelSettings(levelIndex);
        settings.setAutoCost(autoCost);
        enforceAutomaticCostInventory(levelIndex);
    }

    void enforceAutomaticCostInventory(int levelIndex) {
        CustomerSpawnerLevelSettings settings = getLevelSettings(levelIndex);
        if (usesAutomaticCost(settings)) {
            dropCostItems(settings);
        }
    }

    private void dropCostItems(CustomerSpawnerLevelSettings settings) {
        if (level == null || LevelCUtils.isClientSide(level)) {
            return;
        }
        for (ItemStack cost : removeCostItems(settings.getInventory())) {
            Containers.dropItemStack(
                    level,
                    worldPosition.getX() + 0.5D,
                    worldPosition.getY() + 1.0D,
                    worldPosition.getZ() + 0.5D,
                    cost
            );
        }
    }

    static List<ItemStack> removeCostItems(Container inventory) {
        List<ItemStack> costs = new ArrayList<>();
        for (int slot = INVENTORY_ROW_SIZE - 1;
                slot < CustomerSpawnerLevelSettings.OFFER_INVENTORY_SIZE;
                slot += INVENTORY_ROW_SIZE) {
            ItemStack cost = inventory.removeItemNoUpdate(slot);
            if (!cost.isEmpty()) {
                costs.add(cost);
            }
        }
        ItemStack petFoodCost = inventory.removeItemNoUpdate(CustomerSpawnerLevelSettings.PET_FOOD_COST_SLOT);
        if (!petFoodCost.isEmpty()) {
            costs.add(petFoodCost);
        }
        if (!costs.isEmpty()) {
            inventory.setChanged();
        }
        return costs;
    }

    public void publishEvent(CustomerEvents.CustomerEvent event) {
        CustomerEvents.publish(event);
        if (level instanceof ServerLevel serverLevel) {
            CustomerAddonBlockEntity.forEachConnectedAddon(
                    serverLevel, getBlockPos(), addon -> addon.onCustomerEvent(event));
        }
    }

    public void spawnCustomer() {
        if (level instanceof ServerLevel && !CustomerPet.arePetsLoaded(level)) {
            return;
        }
        CustomerSpawnerLevelSettings settings = getActiveLevelSettings();
        boolean automaticCost = usesAutomaticCost(settings);
        if (automaticCost) {
            dropCostItems(settings);
        }
        MerchantOffers offers = getOffersFromInventory(
                level.getRandom(),
                settings.getInventory(),
                CustomerSpawnerBlockEntity::getPaymentItem,
                automaticCost
        );
        if (!offers.isEmpty()) {
            BlockState counterBlockState = level.getBlockState(getBlockPos().above());
            BlockState avoidBlockState = level.getBlockState(getBlockPos().below());
            if (!CustomerCounter.canUseAsAvoidBlock(avoidBlockState)) {
                avoidBlockState = null;
            }
            CustomerSpawnerMode spawnerMode =
                    getBlockState().getValue(
                            CustomerSpawnerBlock.STATE_SPAWN_MODE
                    );
            CustomerVillagerEntity customer = CustomerVillagerEntity.spawn(
                    level,
                    getBlockPos(),
                    offers,
                    counterBlockState,
                    avoidBlockState
            );
            if (customer != null) {
                float variationSeed = level.getRandom().nextFloat();
                customer.setAppearanceContext(
                        CustomersVillagerAppearances.DEFAULT,
                        variationSeed,
                        spawnerMode,
                        false
                );
                CustomersVillagerAppearances.selectAndApply(
                        settings.getEnabledAppearanceIds(),
                        customer,
                        level.getRandom()::nextInt
                );
                customerIds.add(customer.getUUID());
                CustomerAddonPetsBlockEntity.trySpawnCustomerPet(
                        this, customer, settings.getPetSettings(), settings.getPetFoodCost(), automaticCost, false
                );
                setChanged();
                if (level instanceof ServerLevel serverLevel) {
                    publishEvent(new CustomerEvents.CustomerSpawned(serverLevel, getBlockPos(), spawnerMode, customer));
                }
            }
        }
    }

    public boolean canSpawnPetFor(UUID customerId) {
        return customerIds.contains(customerId) && !customerPets.containsKey(customerId);
    }

    public void trackCustomerPet(UUID customerId, UUID petId, @Nullable ItemStack addonFood) {
        customerPets.put(customerId, new CustomerPetLink(petId, addonFood));
        setChanged();
    }

    private void updateSpawned() {
        Set<UUID> idsToRemove = new HashSet<>();
        for (UUID customerId : customerIds) {
            try {
                Entity entity = ((ServerLevel)level).getEntity(customerId);
                if (entity instanceof CustomerVillagerEntity customer) {
                    if (!customer.isAlive() || customer.isRemoved()) {
                        idsToRemove.add(customerId);
                    }
                } else if (reservationCleanupLoadTicks >= RESERVATION_CLEANUP_LOAD_GRACE_TICKS) {
                    idsToRemove.add(customerId);
                }
            } catch (Throwable t) {
                LOGGER.warn("Removing customer " + customerId + " from tracking because of error", t);
                idsToRemove.add(customerId);
            }
        }
        for (UUID customerId : idsToRemove) {
            discardCustomerPet(customerId);
        }
        customerIds.removeAll(idsToRemove);
        for (UUID customerId : new ArrayList<>(customerPets.keySet())) {
            if (!customerIds.contains(customerId)) {
                discardCustomerPet(customerId);
            }
        }
        if (level instanceof ServerLevel serverLevel &&
                reservationCleanupLoadTicks >= RESERVATION_CLEANUP_LOAD_GRACE_TICKS) {
            customerPets.entrySet().removeIf(entry -> {
                Entity pet = serverLevel.getEntity(entry.getValue().petId());
                if (pet == null || !pet.isAlive() || pet.isRemoved()) {
                    return true;
                }
                CustomerPet.updateInvulnerability(
                        level,
                        entry.getValue().petId(),
                        CustomersServices.config().customersAreInvulnerable()
                );
                return false;
            });
        }
        if (needsCustomerPetGoalSetup) {
            setupLoadedCustomerPetGoals();
        }
    }

    private void discardCustomerPet(UUID customerId) {
        CustomerPetLink pet = customerPets.remove(customerId);
        if (pet != null) {
            CustomerPet.discard(level, pet.petId());
        }
    }

    public void removeCustomer(UUID customerId) {
        customerIds.remove(customerId);
        discardCustomerPet(customerId);
        setChanged();
    }

    private void setupLoadedCustomerPetGoals() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean unresolved = false;
        for (Map.Entry<UUID, CustomerPetLink> customerPet : customerPets.entrySet()) {
            Entity customer = serverLevel.getEntity(customerPet.getKey());
            Entity pet = serverLevel.getEntity(customerPet.getValue().petId());
            if (customer == null || pet == null) {
                unresolved = true;
                continue;
            }
            CustomerPet.setupGoals(level, customerPet.getValue().petId(), customerPet.getKey());
        }
        needsCustomerPetGoalSetup =
                unresolved && reservationCleanupLoadTicks < RESERVATION_CLEANUP_LOAD_GRACE_TICKS;
    }

    boolean isPetItem(UUID customerId, ItemStack item) {
        CustomerPetLink pet = customerPets.get(customerId);
        if (pet == null) {
            return false;
        }
        String petTypeId = CustomerPet.getPetTypeId(level, pet.petId());
        if (petTypeId == null) {
            return false;
        }
        if (pet.addonFood() != null) {
            return !pet.addonFood().isEmpty() && ItemStackCUtils.isSameItemAndTags(pet.addonFood(), item);
        }
        CustomerPet.PetType petType = CustomerPet.getAvailablePetTypes(level).stream()
                .filter(type -> type.entityId().equals(petTypeId))
                .findFirst()
                .orElseThrow();
        ItemStack petFood = getActiveLevelSettings().getPetFood(petType);
        return !petFood.isEmpty() && ItemStackCUtils.isSameItemAndTags(petFood, item);
    }

    void playPetLove(UUID customerId, ItemStack tradedItem) {
        if (!isPetItem(customerId, tradedItem)) {
            return;
        }
        CustomerPet.playLove(level, customerPets.get(customerId).petId());
    }

    private long countActiveCustomers() {
        ServerLevel serverLevel = (ServerLevel) level;
        return customerIds.stream()
                .map(serverLevel::getEntity)
                .filter(CustomerVillagerEntity.class::isInstance)
                .map(CustomerVillagerEntity.class::cast)
                .filter(customer -> customer.getState() != null)
                .filter(customer -> customer.getState().countsTowardSpawnerLimit())
                .count();
    }

    static Set<UUID> getPlayerIdsInRange(
            BlockPos spawnerPos,
            Collection<ServerPlayer> players,
            double range
    ) {
        double rangeSquared = range * range;
        Set<UUID> playerIds = new HashSet<>();
        for (ServerPlayer player : players) {
            if (
                    player.blockPosition().distToCenterSqr(
                            spawnerPos.getCenter()
                    ) <= rangeSquared
            ) {
                playerIds.add(player.getUUID());
            }
        }
        return playerIds;
    }
    static List<CustomerVillagerEntity> getActiveCustomers(
            ServerLevel serverLevel,
            Collection<UUID> customerIds
    ) {
        return customerIds.stream()
                .filter(customerId ->
                        CustomerVillagerEntity.isActiveCustomer(
                                serverLevel,
                                customerId
                        ))
                .map(serverLevel::getEntity)
                .map(CustomerVillagerEntity.class::cast)
                .toList();
    }

    static PlayerRangeChanges getPlayerRangeChanges(
            Set<UUID> currentPlayerIds,
            Set<UUID> nextPlayerIds
    ) {
        Set<UUID> entering = new HashSet<>(nextPlayerIds);
        entering.removeAll(currentPlayerIds);
        Set<UUID> leaving = new HashSet<>(currentPlayerIds);
        leaving.removeAll(nextPlayerIds);
        return new PlayerRangeChanges(entering, leaving);
    }

    static Set<UUID> getPlayerIdsToAddToBossBar(
            Set<UUID> bossBarPlayerIds,
            Set<UUID> inRangePlayerIds
    ) {
        Set<UUID> playerIdsToAdd = new HashSet<>(inRangePlayerIds);
        playerIdsToAdd.removeAll(bossBarPlayerIds);
        return Set.copyOf(playerIdsToAdd);
    }

    record PlayerRangeChanges(
            Set<UUID> entering,
            Set<UUID> leaving
    ) {
        PlayerRangeChanges {
            entering = Set.copyOf(entering);
            leaving = Set.copyOf(leaving);
        }
    }
    public void addPlayer(UUID playerId) {
        if (!playerIds.contains(playerId)) {
            updatePlayers();
        }
    }
    public void updatePlayers() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        List<ServerPlayer> levelPlayers = serverLevel.players();
        Set<UUID> nextPlayerIds = getPlayerIdsInRange(
                getBlockPos(),
                levelPlayers,
                PLAYER_VIEW_RANGE
        );
        PlayerRangeChanges changes = getPlayerRangeChanges(
                playerIds,
                nextPlayerIds
        );
        GlobalPos streakSource = GlobalPos.of(serverLevel.dimension(), worldPosition);

        for (UUID playerId : changes.leaving()) {
            ServerPlayer player = serverLevel.getServer()
                    .getPlayerList()
                    .getPlayer(playerId);
            ServingStreakEffect.removeSource(playerId, player, streakSource);
            if (player != null) {
                if (progressBar != null) {
                    progressBar.removePlayer(player);
                }
                sendSnapshotRemoval(player);
            }
        }

        playerIds.clear();
        playerIds.addAll(nextPlayerIds);
        refreshStreakEffects();

        Map<UUID, ServerPlayer> playersById = new HashMap<>();
        for (ServerPlayer player : levelPlayers) {
            playersById.put(player.getUUID(), player);
        }

        if (progressBar != null) {
            Set<UUID> bossBarPlayerIds = progressBar.getPlayers()
                    .stream()
                    .map(ServerPlayer::getUUID)
                    .collect(Collectors.toSet());
            Set<UUID> playerIdsToAdd = getPlayerIdsToAddToBossBar(
                    bossBarPlayerIds,
                    playerIds
            );
            for (UUID playerId : playerIdsToAdd) {
                ServerPlayer player = playersById.get(playerId);
                if (player != null) {
                    progressBar.addPlayer(player);
                }
            }
        }

        CustomerSpawnerSnapshot snapshot = createSnapshot(serverLevel);
        for (UUID playerId : playerIds) {
            ServerPlayer player = playersById.get(playerId);
            if (player != null) {
                NetworkManager.sendToPlayer(
                        player,
                        new CustomerSpawnerSnapshotPayload(
                                getBlockPos(),
                                Optional.of(snapshot)
                        )
                );
            }
        }
    }

    private CustomerSpawnerSnapshot createSnapshot(ServerLevel serverLevel) {
        List<CustomerVillagerEntity> customers = getActiveCustomers(
                serverLevel,
                customerIds
        );
        BlockState state = getBlockState();
        Optional<UUID> bossEventId =
                progressBar != null && progressBar.isVisible()
                        ? Optional.of(progressBar.getId())
                        : Optional.empty();
        return CustomerSpawnerSnapshotFactory.create(
                getBlockPos(),
                state.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE),
                bossEventId,
                customers
        );
    }

    private void sendSnapshotRemoval(ServerPlayer player) {
        NetworkManager.sendToPlayer(
                player,
                new CustomerSpawnerSnapshotPayload(
                        getBlockPos(),
                        Optional.empty()
                )
        );
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel) {
            CustomerSpawnerCache.remove(level, worldPosition);
        }
        if (level instanceof ServerLevel serverLevel) {
            GlobalPos streakSource = GlobalPos.of(serverLevel.dimension(), worldPosition);
            for (UUID playerId : playerIds) {
                ServerPlayer player = serverLevel.getServer()
                        .getPlayerList()
                        .getPlayer(playerId);
                ServingStreakEffect.removeSource(playerId, player, streakSource);
                if (player != null) {
                    sendSnapshotRemoval(player);
                }
            }
            if (progressBar != null) {
                progressBar.removeAllPlayers();
            }
            playerIds.clear();
        }
        super.setRemoved();
    }
    public void sendPlayersMessage(Component message) {
        if (!LevelCUtils.isClientSide(level)) {
            for (UUID playerId : playerIds) {
                try {
                    Player player = level.getPlayerByUUID(playerId);
                    PlayerCUtils.sendActionBarMessage(player, message);
                } catch (Throwable t) {
                    LOGGER.warn("Unable to send message to player because of error", t);
                }
            }
        }
    }

    public void sendPlayersTitle(Component title) {
        if (!LevelCUtils.isClientSide(level)) {
            for (UUID playerId : playerIds) {
                try {
                    if (level.getPlayerByUUID(playerId) instanceof ServerPlayer player) {
                        PlayerCUtils.sendTitle(player, title, 10, 130, 10);
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Unable to send title to player because of error", t);
                }
            }
        }
    }

    public void sendPlayersSound(ResourceLocation soundId) {
        if (!LevelCUtils.isClientSide(level)) {
            for (UUID playerId : playerIds) {
                try {
                    if (level.getPlayerByUUID(playerId) instanceof ServerPlayer player) {
                        PlayerCUtils.sendSound(player, soundId);
                    }
                } catch (Throwable t) {
                    LOGGER.warn("Unable to send sound to player because of error", t);
                }
            }
        }
    }

    public void sendPlayersChat(Component message) {
        if (!LevelCUtils.isClientSide(level)) {
            for (UUID playerId : playerIds) {
                try {
                    Player player = level.getPlayerByUUID(playerId);
                    PlayerCUtils.sendSystemMessage(player, message);
                } catch (Throwable t) {
                    LOGGER.warn("Unable to send chat to player because of error", t);
                }
            }
        }
    }

    private boolean hasScoreboard() {
        return totalCustomers > 0;
    }

    private void scoreboardReset() {
        totalCustomers = 0;
        numCustomersServed = 0;
        totalItemsWanted = 0;
        numCustomersGaveUp = 0;
        itemsServed.clear();
        itemsCrafted.clear();
    }

    private float scoreboardGetPercentage() {
        return totalItemsWanted <= 0 ? 0.0F : Mth.clamp((float)itemsServed.total() / totalItemsWanted, 0.0F, 1.0F);
    }

    private void sendShiftFinishedPayload(CustomerSpawnerMode spawnerMode, int activeLevel) {
        CustomerShiftFinishedPayload payload = new CustomerShiftFinishedPayload(
                spawnerMode,
                scoreboardGetPercentage(),
                scoreboardGetPercentage() >= getLevelRequiredScore(activeLevel),
                totalCustomers,
                numCustomersServed,
                numCustomersGaveUp,
                itemsServed.playerScores(),
                itemsCrafted.playerScores(),
                itemsServed.automatedScore(),
                itemsCrafted.automatedScore()
        );
        for (UUID playerId : playerIds) {
            try {
                Player player = level.getPlayerByUUID(playerId);
                if (player instanceof ServerPlayer serverPlayer) {
                    NetworkManager.sendToPlayer(serverPlayer, payload);
                }
            } catch (Throwable throwable) {
                LOGGER.warn("Unable to send completed customer shift results to player {}", playerId, throwable);
            }
        }
    }

    private void emitShiftFinished(
            CustomerSpawnerMode spawnerMode,
            int activeLevel
    ) {
        emitShiftFinished(spawnerMode, activeLevel, this::publishEvent);
    }

    void emitShiftFinished(
            CustomerSpawnerMode spawnerMode,
            int activeLevel,
            Consumer<CustomerEvents.ShiftFinished> eventEmitter
    ) {
        eventEmitter.accept(new CustomerEvents.ShiftFinished(
                (ServerLevel)(getLevel()),
                getBlockPos(),
                spawnerMode,
                activeLevel,
                scoreboardGetPercentage(),
                totalCustomers,
                numCustomersServed,
                numCustomersGaveUp,
                totalItemsWanted,
                itemsCrafted.playerScores(),
                itemsServed.playerScores(),
                itemsCrafted.automatedScore(),
                itemsServed.automatedScore()

        ));
    }



    private void scoreboardShow() {
    }

    private void scoreboardShowFinal() {
        CustomerSpawnerMode spawnerMode = getBlockState().getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);
        if (!CustomerSpawnerMode.shouldShowScore(spawnerMode)) {
            return;
        }
        if (!shouldShowFinalScore(
                itemsServed.playerScores(),
                itemsCrafted.playerScores(),
                itemsServed.automatedScore(),
                itemsCrafted.automatedScore()
        )) {
            return;
        }

        int color = 0x36991C;
        if (scoreboardGetPercentage() <= 0.25) {
            color = 0xFF0000;
        } else if (scoreboardGetPercentage() <= 0.50) {
            color = 0xFE8B00;
        }

        int activeLevel = getActiveLevel();
        sendShiftFinishedPayload(spawnerMode, activeLevel);
        emitShiftFinished(spawnerMode, activeLevel);
        sendScoresToLeaderboard(spawnerMode, activeLevel);

        Component summary = ComponentCUtils.withColor(Component.translatable(
                "messages.customers.scoreboard.summary",
                spawnerMode.getTitle(),
                (int)(scoreboardGetPercentage() * 100) + "%"
        ), color);
        sendPlayersMessage(summary);

        sendPlayersChat(summary);
        sendPlayersChat(ComponentCUtils.withColor(Component.translatable(
                "messages.customers.scoreboard.detail.total_customers",
                totalCustomers
        ), color));
        sendPlayersChat(ComponentCUtils.withColor(Component.translatable(
                "messages.customers.scoreboard.detail.customers_served",
                numCustomersServed
        ), color));
        sendPlayersChat(ComponentCUtils.withColor(Component.translatable(
                "messages.customers.scoreboard.detail.customers_gave_up",
                numCustomersGaveUp
        ), color));
        for (UUID playerId : itemsServed.playerScores().keySet()) {
            try {
                Player player = level.getPlayerByUUID(playerId);
                sendPlayersChat(ComponentCUtils.withColor(Component.translatable(
                        "messages.customers.scoreboard.detail.player_served_items",
                        player.getDisplayName(),
                        itemsServed.playerScores().get(playerId),
                        totalItemsWanted
                ), color));
            } catch (Throwable t) {
                LOGGER.warn("Unable to add player score because of error", t);
            }
        }
    }

    private void sendScoresToLeaderboard(CustomerSpawnerMode spawnerMode, int activeLevel) {
        CustomerLeaderboardBlockEntity leaderboard =
                getActiveLevelLeaderboard();
        if (leaderboard == null) {
            return;
        }

        sendScoresToLeaderboard(spawnerMode, activeLevel, leaderboard, this::publishEvent);
    }

    void sendScoresToLeaderboard(
            CustomerSpawnerMode spawnerMode,
            int activeLevel,
            CustomerLeaderboardBlockEntity leaderboard,
            Consumer<CustomerEvents.LeaderboardChanged> eventConsumer
    ) {
        int leaderboardLevel = activeLevel + 1;
        Map<UUID, Float> previousScores = leaderboard.getScores(
                worldPosition,
                spawnerMode,
                leaderboardLevel
        );

        Set<UUID> playerIds = new HashSet<>(itemsServed.playerScores().keySet());
        playerIds.addAll(itemsCrafted.playerScores().keySet());
        for (UUID playerId : playerIds) {
            leaderboard.addScore(worldPosition, spawnerMode, leaderboardLevel, playerId, scoreboardGetPercentage());
        }
        Map<UUID, Float> scores = leaderboard.getScores(worldPosition, spawnerMode, leaderboardLevel);
        if (!scores.equals(previousScores)) {
            eventConsumer.accept(new CustomerEvents.LeaderboardChanged(
                    (ServerLevel) level,
                    worldPosition,
                    spawnerMode,
                    leaderboard.getBlockPos(),
                    activeLevel,
                    scores,
                    previousScores
            ));
        }
    }

    static boolean shouldShowFinalScore(
            Map<UUID, Integer> servedByPlayer,
            Map<UUID, Integer> craftedByPlayer,
            int automatedServed,
            int automatedCrafted
    ) {
        return hasPositivePlayerScore(servedByPlayer)
                || hasPositivePlayerScore(craftedByPlayer)
                || automatedServed > 0
                || automatedCrafted > 0;
    }

    private static boolean hasPositivePlayerScore(
            Map<UUID, Integer> scores
    ) {
        return scores.values().stream()
                .anyMatch(score -> score != null && score > 0);
    }

    public void scoreboardAddCustomer() {
        totalCustomers++;
        setChanged();
    }

    public void scoreboardAddItemsWanted(int numItemsWanted) {
        totalItemsWanted += numItemsWanted;
        setChanged();
    }

    public void scoreboardAddCustomerServed() {
        numCustomersServed++;
        changeStreakScore(CustomersServices.config().servedStreakIncrease());
        setChanged();
    }

    public void scoreboardAddCustomerGaveUp() {
        numCustomersGaveUp++;
        changeStreakScore(CustomersServices.config().servedStreakPenalty());
        setChanged();
    }

    public float getStreakScore() {
        return CustomersServices.config().servedStreakEnabled() ? streakScore : 0.0F;
    }

    private void changeStreakScore(double change) {
        if (!CustomersServices.config().servedStreakEnabled()) {
            if (streakScore != 0.0F) {
                resetStreak();
            }
            return;
        }
        float updated = ServingStreakEffect.scoreAfter(streakScore, change);
        if (updated != streakScore) {
            streakScore = updated;
            refreshStreakEffects();
            setChanged();
        }
    }

    private void resetStreak() {
        boolean hadStreak = streakScore != 0.0F;
        streakScore = 0.0F;
        if (level instanceof ServerLevel serverLevel) {
            GlobalPos source = GlobalPos.of(serverLevel.dimension(), worldPosition);
            for (UUID playerId : playerIds) {
                ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(playerId);
                ServingStreakEffect.removeSource(playerId, player, source);
            }
        }
        if (hadStreak) {
            setChanged();
        }
    }

    private void refreshStreakEffects() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int effectLevel = ServingStreakEffect.levelForScore(getStreakScore());
        GlobalPos source = GlobalPos.of(serverLevel.dimension(), worldPosition);
        for (UUID playerId : playerIds) {
            if (!itemsServed.playerScores().containsKey(playerId)
                    && !itemsCrafted.playerScores().containsKey(playerId)) {
                continue;
            }
            ServerPlayer player = serverLevel.getServer().getPlayerList().getPlayer(playerId);
            if (player != null) {
                ServingStreakEffect.setSource(player, source, effectLevel);
            }
        }
    }

    /**
     * Credits item units served by a player or automation.
     *
     * @param playerId serving player, or null for automation
     * @param itemCount item units served
     */
    public void scoreboardAddItemsServed(
            @Nullable UUID playerId,
            int itemCount
    ) {
        itemsServed.add(playerId, itemCount);
        if (playerId != null && itemCount > 0) {
            refreshStreakEffects();
        }
        setChanged();
    }

    public long getTimeOfDay() {
        if (level != null) {
            return (level.getDayTime() + 6000L) % 24000L;
        }
        return -1;
    }

    public boolean shouldBeSpawning(long timeOffset) {
        if (level != null) {
            BlockState state = getBlockState();
            if (state != null && !state.getValue(CustomerSpawnerBlock.STATE_DISABLED)) {
                CustomerSpawnerMode spawnerMode = state.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);
                long timeOfDay = getTimeOfDay();
                boolean shouldSpawn = CustomerSpawnerMode.shouldSpawn(spawnerMode, timeOfDay);
                if (!shouldSpawn && timeOffset != 0) {
                    shouldSpawn = CustomerSpawnerMode.shouldSpawn(spawnerMode, timeOfDay);
                }
                if (shouldSpawn) {
                    BlockState counterBlockState = level.getBlockState(getBlockPos().above());
                    if (!counterBlockState.isAir() && !getActiveLevelSettings().getInventory().isEmpty()) {
                        List<BlockPos> counterPositions = getCounterPositions(
                                counterBlockState,
                                CustomersServices.config().maxCounterDistance(),
                                CustomerSpawner.CUSTOMER_SPAWNER_BLOCK.get()
                        );
                        if (!counterPositions.isEmpty()) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public boolean shouldBeSpawning() {
        return shouldBeSpawning(0);
    }

    public float getProgress() {
        BlockState state = getBlockState();
        if (state != null) {
            CustomerSpawnerMode spawnerMode = state.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);
            long timeOfDay = getTimeOfDay();
            return CustomerSpawnerMode.generateProgress(spawnerMode, timeOfDay);
        }
        return 0.0F;
    }

    private void updateOutputSignal() {
        if (level != null) {
            level.updateNeighbourForOutputSignal(getBlockPos(), getBlockState().getBlock());
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, CustomerSpawnerBlockEntity entity) {
        if (!LevelCUtils.isClientSide(level)) {
            if (entity.streakScore != 0.0F && !CustomersServices.config().servedStreakEnabled()) {
                entity.resetStreak();
            }
            if (entity.reservationCleanupLoadTicks < RESERVATION_CLEANUP_LOAD_GRACE_TICKS) {
                entity.reservationCleanupLoadTicks++;
            }
            if (entity.ticksSinceTicksDisabledCheck == 0 || entity.ticksSinceTicksDisabledCheck > 20) {
                try {
                    entity.ticksDisabled = SearchUtils.findEntitiesInSphere(level, Player.class, pos, 64, (p, e) -> true).isEmpty();
                } catch (Throwable t) {
                    entity.ticksDisabled = false;
                }
                entity.ticksSinceTicksDisabledCheck = 0;
            }
            entity.ticksSinceTicksDisabledCheck++;
            if (entity.ticksDisabled) {
                return;
            }

            if (entity.needsUpdate) {
                if (entity.updateDelayTicks <= 0) {
                    entity.needsUpdate = false;
                    entity.updateState();
                }
                entity.updateDelayTicks--;
            }

            if (
                    entity.ticksSinceUpdatePlayers == 0 ||
                    entity.ticksSinceUpdatePlayers >= 20
            ) {
                entity.ticksSinceUpdatePlayers = 0;
                entity.updatePlayers();
            }
            entity.ticksSinceUpdatePlayers++;

            if (entity.spawnCheckTicks > SPAWN_CHECK_MAX_TICKS) {
                if (entity.needsCustomerPetGoalSetup) {
                    entity.setupLoadedCustomerPetGoals();
                }
                entity.updateSpawned();

                CustomerSpawnerMode spawnerMode = state.getValue(CustomerSpawnerBlock.STATE_SPAWN_MODE);
                boolean shouldSpawn = entity.shouldBeSpawning();
                if (entity.lastShouldSpawn == null || entity.lastShouldSpawn != shouldSpawn) {
                    entity.updateOutputSignal();
                }
                entity.lastShouldSpawn = shouldSpawn;
                if (shouldSpawn) {
                    entity.isSpawning = true;
                    float progress = entity.getProgress();
                    int maxCustomers = CustomerSpawnerMode.getVariedMaxCustomers(
                            spawnerMode,
                            entity.getMaxCustomers(),
                            progress
                    );
                    if (entity.countActiveCustomers() < maxCustomers) {
                        entity.spawnCustomer();
                    }

                    if (CustomerSpawnerMode.shouldShowProgress(spawnerMode)) {
                        if (entity.progressBar == null) {
                            entity.progressBar = new ServerBossEvent(
                                    getProgressBarTitle(spawnerMode, entity.getActiveLevel()),
                                    BossEvent.BossBarColor.GREEN,
                                    BossEvent.BossBarOverlay.PROGRESS
                            );
                            entity.progressBar.setPlayBossMusic(false);
                            entity.progressBar.setCreateWorldFog(false);
                            entity.progressBar.setDarkenScreen(false);
                            entity.updatePlayers();
                        }
                        entity.progressBar.setProgress(1.0F - progress);
                        Component progressBarTitle = getProgressBarTitle(spawnerMode, entity.getActiveLevel());
                        if (entity.progressBar.getName().getString() != progressBarTitle.getString()) {
                            entity.progressBar.setName(progressBarTitle);
                        }
                        BossEvent.BossBarColor progressBarColor = BossEvent.BossBarColor.GREEN;
                        if (entity.progressBar.getProgress() <= 0.25F) {
                            progressBarColor = BossEvent.BossBarColor.RED;
                        } else if (entity.progressBar.getProgress() <= 0.5F) {
                            progressBarColor = BossEvent.BossBarColor.YELLOW;
                        }
                        if (entity.progressBar.getColor() != progressBarColor) {
                            entity.progressBar.setColor(progressBarColor);
                        }
                        entity.progressBar.setVisible(true);
                    } else if (entity.progressBar != null) {
                        entity.progressBar.setVisible(false);
                    }
                } else {
                    if (entity.isSpawning) {
                        entity.isSpawning = false;
                        if (level instanceof ServerLevel serverLevel) {
                            entity.publishEvent(new CustomerEvents.SpawningStopped(serverLevel, pos, spawnerMode));
                        }
                    }
                    if (CustomerSpawnerMode.shouldRemoveCustomers(spawnerMode)) {
                        for (UUID customerId : entity.customerIds) {
                            Entity customerEntity = ((ServerLevel)level).getEntity(customerId);
                            if (
                                    customerEntity instanceof CustomerVillagerEntity customer &&
                                    customer.getState().compareTo(CustomerState.BUYING) <= 0
                            ) {
                                customer.setState(CustomerState.FORCED_GIVING_UP);
                            }
                        }
                    }
                    if (entity.progressBar != null) {
                        entity.progressBar.setVisible(false);
                    }
                    if (entity.hasScoreboard()) {
                        entity.scoreboardShowFinal();
                    }
                    entity.scoreboardReset();
                    entity.resetStreak();
                }
                entity.spawnCheckTicks = 0;
            }
            entity.spawnCheckTicks++;
        }
    }

    private static Component getProgressBarTitle(CustomerSpawnerMode spawnerMode, int levelIndex) {
        return Component.translatable(
                "screen.customers.customer_spawner.progress_title",
                spawnerMode.getTitle(),
                levelIndex + 1
        );
    }
}
