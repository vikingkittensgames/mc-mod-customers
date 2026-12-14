package com.vikingkittens.mc.customers.customer.pets;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import dev.architectury.registry.menu.ExtendedMenuProvider;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.vikingkittens.mc.customers.compatability.ItemStackCUtils;
import com.vikingkittens.mc.customers.compatability.persistence.DataReader;
import com.vikingkittens.mc.customers.compatability.persistence.DataWriter;
import com.vikingkittens.mc.customers.customer.CustomerAddonBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerAddonMenu;
import com.vikingkittens.mc.customers.customer.CustomerEvents;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerLevelSettings;
import com.vikingkittens.mc.customers.customer.CustomerVillagerEntity;
import com.vikingkittens.mc.customers.economy.Economy;

public final class CustomerAddonPetsBlockEntity
        extends CustomerAddonBlockEntity<CustomerAddonPetsBlockEntity.PetsLevelSettings> implements ExtendedMenuProvider {
    public CustomerAddonPetsBlockEntity(BlockPos pos, BlockState state) {
        super(CustomerAddonPets.BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("screen.customers.customer_addon_pets");
    }

    @Override
    public CustomerAddonPetsMenu createMenu(int id, Inventory inventory, Player player) {
        return new CustomerAddonPetsMenu(CustomerAddonPets.MENU.get(), id, inventory, this);
    }

    @Override
    public void saveExtraData(FriendlyByteBuf buffer) {
        CustomerAddonPetsMenu.writeOpeningData(buffer, this);
    }

    void dropPayments(Level level, BlockPos pos) {
        for (int index = 0; index < CustomerAddonMenu.LEVEL_COUNT; index++) {
            Containers.dropContents(level, pos, getLevelSettings(index).paymentInventory());
        }
    }

    @Override
    protected PetsLevelSettings createLevelSettings() {
        return new PetsLevelSettings(this::setChanged);
    }

    @Override
    public void onCustomerEvent(CustomerEvents.CustomerEvent event) {
        if (event instanceof CustomerEvents.CustomerSpawned spawned) {
            onCustomerSpawned(spawned);
        }
    }

    private void onCustomerSpawned(CustomerEvents.CustomerSpawned event) {
        CustomerSpawnerBlockEntity spawner = getCustomerSpawner();
        if (spawner == null || !spawner.getBlockPos().equals(event.spawnerPosition())) {
            return;
        }
        int level = spawner.getActiveLevel();
        CustomerSpawnerLevelSettings spawnerSettings = spawner.getLevelSettings(level);
        PetsLevelSettings settings = getLevelSettings(level);
        if (spawnerSettings.getPetPercentage() == 0.0F && settings.getPetPercentage() > 0.0F) {
            trySpawnAddonPet(spawner, event.customer(), settings, spawnerSettings.isAutoCost());
        }
    }

    private void trySpawnAddonPet(
            CustomerSpawnerBlockEntity spawner, CustomerVillagerEntity customer, PetsLevelSettings settings,
            boolean automaticCost
    ) {
        trySpawnCustomerPet(spawner, customer, settings, settings.getPetFoodCost(), automaticCost, true);
    }

    public static void trySpawnCustomerPet(
            CustomerSpawnerBlockEntity spawner, CustomerVillagerEntity customer, PetsLevelSettings settings,
            ItemStack payment, boolean automaticCost, boolean rememberOfferedFood
    ) {
        UUID customerId = customer.getUUID();
        float chance = settings.getPetPercentage();
        if (!(chance > 0.0F) || !spawner.canSpawnPetFor(customerId) ||
                !(spawner.getLevel() instanceof ServerLevel level) || level.getRandom().nextFloat() >= chance) {
            return;
        }
        List<CustomerPet.PetType> petTypes = CustomerPet.getAvailablePetTypes(level);
        settings.initializePetFoods(petTypes);
        CustomerPet.SpawnedPet spawned = CustomerPet.spawnRandomPetFor(
                level,
                customerId,
                settings.getEnabledPetTypes(petTypes.stream().map(CustomerPet.PetType::entityId).toList())
        );
        if (spawned == null) {
            return;
        }
        CustomerPet.PetType petType = petTypes.stream()
                .filter(type -> type.entityId().equals(spawned.petTypeId()))
                .findFirst()
                .orElseThrow();
        ItemStack petFood = settings.getPetFood(petType);
        MerchantOffers offers = customer.getOffers();
        boolean addedOffer = CustomerSpawnerBlockEntity.addPetFoodOffer(
                offers, petFood, payment, automaticCost, Economy::calculateItemStackCost
        );
        ItemStack addonFood = rememberOfferedFood ? (addedOffer ? petFood.copy() : ItemStack.EMPTY) : null;
        spawner.trackCustomerPet(customerId, spawned.id(), addonFood);
        if (addedOffer) {
            customer.setOffers(offers);
        }
    }

    public static final class PetsLevelSettings extends LevelSettings {
        public static final float DEFAULT_PET_PERCENTAGE = 0.0F;

        private static final String TAG_PET_TYPES_CUSTOMIZED = "petTypesCustomized";
        private static final String TAG_ENABLED_PET_TYPES = "enabledPetTypes";
        private static final String TAG_PET_FOODS = "petFoods";
        private static final String TAG_PET_PERCENTAGE = "petPercentage";
        private static final String TAG_PET_FOOD_COST = "petFoodCost";

        private final Runnable changeListener;
        private float petPercentage = DEFAULT_PET_PERCENTAGE;
        private boolean petTypesCustomized;
        private final LinkedHashSet<String> enabledPetTypes = new LinkedHashSet<>();
        private final LinkedHashMap<String, ItemStack> petFoods = new LinkedHashMap<>();
        private final SimpleContainer payment = new SimpleContainer(1);
        private int revision;

        public PetsLevelSettings(Runnable changeListener) {
            this.changeListener = () -> {
                revision++;
                changeListener.run();
            };
            payment.addListener(container -> changeListener.run());
        }

        public ItemStack getPetFoodCost() {
            return payment.getItem(0).copy();
        }

        public void setPetFoodCost(ItemStack petFoodCost) {
            payment.setItem(0, petFoodCost.copy());
        }

        SimpleContainer paymentInventory() {
            return payment;
        }

        int revision() {
            return revision;
        }

        @Override
        protected void read(DataReader input) {
            readPetSettings(input);
            List<ItemStack> costs = input.getItemStacks(TAG_PET_FOOD_COST, 1);
            payment.getItems().set(0, costs.isEmpty() ? ItemStack.EMPTY : costs.getFirst());
            revision++;
        }

        @Override
        protected void write(DataWriter output) {
            writePetSettings(output);
            output.putItemStacks(TAG_PET_FOOD_COST, List.of(payment.getItem(0)));
        }

        public float getPetPercentage() {
            return petPercentage;
        }

        public void setPetPercentage(float petPercentage) {
            this.petPercentage = clampPetPercentage(petPercentage);
            changeListener.run();
        }

        public List<String> getEnabledPetTypes(Collection<String> availablePetTypeIds) {
            if (!petTypesCustomized) {
                return List.copyOf(availablePetTypeIds);
            }
            return availablePetTypeIds.stream()
                    .filter(enabledPetTypes::contains)
                    .toList();
        }

        public boolean isPetTypeEnabled(String petTypeId) {
            return !petTypesCustomized || enabledPetTypes.contains(petTypeId);
        }

        public boolean isPetTypesCustomized() {
            return petTypesCustomized;
        }

        public List<String> getConfiguredPetTypeIds() {
            return List.copyOf(enabledPetTypes);
        }

        public void setPetTypeSettings(boolean customized, Collection<String> ids) {
            petTypesCustomized = customized;
            enabledPetTypes.clear();
            enabledPetTypes.addAll(ids);
            changeListener.run();
        }

        public Map<String, ItemStack> getConfiguredPetFoods() {
            LinkedHashMap<String, ItemStack> foods = new LinkedHashMap<>();
            petFoods.forEach((id, food) -> foods.put(id, food.copy()));
            return Map.copyOf(foods);
        }

        public void setConfiguredPetFoods(Map<String, ItemStack> foods) {
            petFoods.clear();
            foods.forEach((id, food) -> petFoods.put(id, food.copy()));
            changeListener.run();
        }

        public void setPetTypeEnabled(
                String petTypeId,
                boolean enabled,
                Collection<String> availablePetTypeIds
        ) {
            if (!petTypesCustomized) {
                enabledPetTypes.clear();
                enabledPetTypes.addAll(availablePetTypeIds);
                petTypesCustomized = true;
            }
            if (enabled) {
                enabledPetTypes.add(petTypeId);
            } else {
                enabledPetTypes.remove(petTypeId);
            }
            changeListener.run();
        }

        public void setPetTypesEnabled(Collection<String> availablePetTypeIds, boolean enabled) {
            petTypesCustomized = true;
            enabledPetTypes.clear();
            if (enabled) {
                enabledPetTypes.addAll(availablePetTypeIds);
            }
            changeListener.run();
        }

        public void initializePetFoods(Collection<CustomerPet.PetType> availablePetTypes) {
            boolean changed = false;
            for (CustomerPet.PetType petType : availablePetTypes) {
                ItemStack existingFood = petFoods.get(petType.entityId());
                ItemStack selectedFood = petType.getFood(existingFood);
                if (existingFood == null || !ItemStackCUtils.isSameItemAndTags(selectedFood, existingFood)) {
                    petFoods.put(petType.entityId(), selectedFood);
                    changed = true;
                }
            }
            if (changed) {
                changeListener.run();
            }
        }

        public ItemStack getPetFood(CustomerPet.PetType petType) {
            return petType.getFood(petFoods.get(petType.entityId()));
        }

        public void cyclePetFood(CustomerPet.PetType petType) {
            List<ItemStack> foods = petType.foods();
            ItemStack selectedFood = getPetFood(petType);
            int index = 0;
            for (int foodIndex = 0; foodIndex < foods.size(); foodIndex++) {
                if (ItemStackCUtils.isSameItemAndTags(foods.get(foodIndex), selectedFood)) {
                    index = foodIndex;
                    break;
                }
            }
            petFoods.put(petType.entityId(), foods.get((index + 1) % foods.size()));
            changeListener.run();
        }

        public void readPetSettings(DataReader input) {
            petPercentage = clampPetPercentage(
                    input.getFloat(TAG_PET_PERCENTAGE).orElse(DEFAULT_PET_PERCENTAGE)
            );
            petTypesCustomized = input.getBoolean(TAG_PET_TYPES_CUSTOMIZED);
            enabledPetTypes.clear();
            enabledPetTypes.addAll(input.getStrings(TAG_ENABLED_PET_TYPES));
            petFoods.clear();
            for (DataReader petFoodInput : input.getChildren(TAG_PET_FOODS)) {
                petFoodInput.getString("petTypeId").ifPresent(petTypeId -> {
                    List<ItemStack> food =
                            petFoodInput.getItemStacks("food", 1);
                    if (!food.isEmpty()) {
                        petFoods.put(petTypeId, food.getFirst());
                    }
                });
            }
        }

        public void writePetSettings(DataWriter output) {
            output.putFloat(TAG_PET_PERCENTAGE, petPercentage);
            output.putBoolean(TAG_PET_TYPES_CUSTOMIZED, petTypesCustomized);
            output.putStrings(TAG_ENABLED_PET_TYPES, enabledPetTypes);
            petFoods.forEach((petTypeId, food) -> {
                DataWriter petFoodOutput = output.addChild(TAG_PET_FOODS);
                petFoodOutput.putString("petTypeId", petTypeId);
                petFoodOutput.putItemStacks("food", List.of(food));
            });
        }

        public static float clampPetPercentage(float value) {
            return Mth.clamp(value, 0.0F, 1.0F);
        }
    }
}
