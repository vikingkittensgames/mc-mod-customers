package com.vikingkittens.mc.customers.customer;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import com.vikingkittens.mc.customers.appearance.CustomersVillagerAppearanceSettings;
import com.vikingkittens.mc.customers.common.SpawnerInventoryLocks;
import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;
import com.vikingkittens.mc.customers.compatability.persistence.PersistedContainer;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsBlockEntity.PetsLevelSettings;
import com.vikingkittens.mc.customers.customer.pets.CustomerPet;

public final class CustomerSpawnerLevelSettings {
    public static final float MINIMUM_REQUIRED_STARS = 0.5F;
    public static final float MAXIMUM_REQUIRED_STARS = 5.0F;
    public static final float DEFAULT_REQUIRED_STARS = 3.0F;
    public static final float DEFAULT_PET_PERCENTAGE = PetsLevelSettings.DEFAULT_PET_PERCENTAGE;
    public static final int OFFER_INVENTORY_SIZE = 54;
    public static final int PET_FOOD_COST_SLOT = OFFER_INVENTORY_SIZE;
    public static final int INVENTORY_SIZE = OFFER_INVENTORY_SIZE + 1;

    private static final String TAG_APPEARANCE_SETTINGS = "appearanceSettings";
    private static final String TAG_INVENTORY = "inventory";
    private static final String TAG_MAX_CUSTOMERS = "maxCustomers";
    private static final String TAG_REQUIRED_STARS = "requiredStars";
    private static final String TAG_AUTO_COST = "autoCost";

    private final Runnable changeListener;
    private final PersistedContainer inventory;
    private final SpawnerInventoryLocks inventoryLocks = new SpawnerInventoryLocks(INVENTORY_SIZE);
    private final CustomersVillagerAppearanceSettings appearanceSettings =
            new CustomersVillagerAppearanceSettings();
    private float requiredStars = DEFAULT_REQUIRED_STARS;
    private final PetsLevelSettings petSettings;
    private int maxCustomers;
    private boolean autoCost;

    public CustomerSpawnerLevelSettings(
            int defaultMaxCustomers,
            Runnable changeListener,
            Predicate<Player> validity
    ) {
        this.changeListener = changeListener;
        petSettings = new PetsLevelSettings(changeListener);
        maxCustomers = CustomerSpawnerBlockEntity.clampMaxCustomers(defaultMaxCustomers);
        inventory = new PersistedContainer(INVENTORY_SIZE, changeListener, validity);
    }

    public Container getInventory() {
        return inventory;
    }

    public ItemStack getPetFoodCost() {
        return inventory.getItem(PET_FOOD_COST_SLOT);
    }

    PersistedContainer getPersistedInventory() {
        return inventory;
    }

    public boolean isInventoryLocked(int slot) {
        return inventoryLocks.isLocked(slot);
    }

    void writeLockedInventory(DataWriter output) {
        inventoryLocks.writeLockedInventory(output, inventory);
    }

    void readLockedInventory(DataReader input) {
        inventoryLocks.readLockedInventory(input, inventory);
    }

    SpawnerInventoryLocks getInventoryLocks() {
        return inventoryLocks;
    }

    void dropUnlocked(Level level, BlockPos pos) {
        inventoryLocks.dropUnlocked(level, pos, inventory);
    }

    public float getRequiredStars() {
        return requiredStars;
    }

    public void setRequiredStars(float requiredStars) {
        this.requiredStars = clampRequiredStars(requiredStars);
        changeListener.run();
    }

    public int getMaxCustomers() {
        return maxCustomers;
    }

    public boolean isAutoCost() {
        return autoCost;
    }

    public void setAutoCost(boolean autoCost) {
        this.autoCost = autoCost;
        changeListener.run();
    }

    public void setMaxCustomers(int maxCustomers) {
        this.maxCustomers = CustomerSpawnerBlockEntity.clampMaxCustomers(maxCustomers);
        changeListener.run();
    }

    PetsLevelSettings getPetSettings() {
        return petSettings;
    }

    public float getPetPercentage() {
        return petSettings.getPetPercentage();
    }

    public void setPetPercentage(float petPercentage) {
        petSettings.setPetPercentage(petPercentage);
    }

    public List<String> getEnabledPetTypes(Collection<String> availablePetTypeIds) {
        return petSettings.getEnabledPetTypes(availablePetTypeIds);
    }

    public boolean isPetTypeEnabled(String petTypeId) {
        return petSettings.isPetTypeEnabled(petTypeId);
    }

    public boolean isPetTypesCustomized() {
        return petSettings.isPetTypesCustomized();
    }

    List<String> getConfiguredPetTypeIds() {
        return petSettings.getConfiguredPetTypeIds();
    }

    void setPetTypeSettings(boolean customized, Collection<String> ids) {
        petSettings.setPetTypeSettings(customized, ids);
    }

    Map<String, ItemStack> getConfiguredPetFoods() {
        return petSettings.getConfiguredPetFoods();
    }

    void setConfiguredPetFoods(Map<String, ItemStack> foods) {
        petSettings.setConfiguredPetFoods(foods);
    }

    public void setPetTypeEnabled(
            String petTypeId,
            boolean enabled,
            Collection<String> availablePetTypeIds
    ) {
        petSettings.setPetTypeEnabled(petTypeId, enabled, availablePetTypeIds);
    }

    public void setPetTypesEnabled(Collection<String> availablePetTypeIds, boolean enabled) {
        petSettings.setPetTypesEnabled(availablePetTypeIds, enabled);
    }

    public void initializePetFoods(Collection<CustomerPet.PetType> availablePetTypes) {
        petSettings.initializePetFoods(availablePetTypes);
    }

    public ItemStack getPetFood(CustomerPet.PetType petType) {
        return petSettings.getPetFood(petType);
    }

    public void cyclePetFood(CustomerPet.PetType petType) {
        petSettings.cyclePetFood(petType);
    }

    public List<ResourceLocation> getEnabledAppearanceIds() {
        return appearanceSettings.getEnabledAppearances();
    }

    public void setEnabledAppearanceIds(Collection<ResourceLocation> appearanceIds) {
        appearanceSettings.setEnabledAppearances(appearanceIds);
        changeListener.run();
    }

    CustomersVillagerAppearanceSettings getAppearanceSettings() {
        return appearanceSettings;
    }

    void read(DataReader input) {
        requiredStars = clampRequiredStars(
                input.getFloat(TAG_REQUIRED_STARS).orElse(DEFAULT_REQUIRED_STARS)
        );
        maxCustomers = CustomerSpawnerBlockEntity.clampMaxCustomers(
                input.getInt(TAG_MAX_CUSTOMERS).orElse(maxCustomers)
        );
        petSettings.readPetSettings(input);
        appearanceSettings.read(input.childOrEmpty(TAG_APPEARANCE_SETTINGS));
        autoCost = input.getBoolean(TAG_AUTO_COST);

        List<ItemStack> itemStacks =
                input.getItemStacks(TAG_INVENTORY, INVENTORY_SIZE);
        for (int slot = 0; slot < Math.min(inventory.getContainerSize(), itemStacks.size()); slot++) {
            inventory.setItem(slot, itemStacks.get(slot));
        }
        inventoryLocks.read(input.childOrEmpty("inventoryLocks"));
    }

    void write(DataWriter output) {
        output.putFloat(TAG_REQUIRED_STARS, requiredStars);
        output.putInt(TAG_MAX_CUSTOMERS, maxCustomers);
        output.putBoolean(TAG_AUTO_COST, autoCost);
        petSettings.writePetSettings(output);
        appearanceSettings.write(output.child(TAG_APPEARANCE_SETTINGS));

        List<ItemStack> itemStacks = new ArrayList<>(inventory.getContainerSize());
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            itemStacks.add(inventory.getItem(slot));
        }
        output.putItemStacks(TAG_INVENTORY, itemStacks);
        inventoryLocks.write(output.child("inventoryLocks"));
    }

    public static float clampRequiredStars(float value) {
        return Mth.clamp(
                Math.round(value * 2.0F) / 2.0F,
                MINIMUM_REQUIRED_STARS,
                MAXIMUM_REQUIRED_STARS
        );
    }

    public static float clampPetPercentage(float value) {
        return PetsLevelSettings.clampPetPercentage(value);
    }

    public static int petPercentageToPercent(float value) {
        return Math.round(clampPetPercentage(value) * 100.0F);
    }

    public static float percentToPetPercentage(int value) {
        return Mth.clamp(value, 0, 100) / 100.0F;
    }
}
