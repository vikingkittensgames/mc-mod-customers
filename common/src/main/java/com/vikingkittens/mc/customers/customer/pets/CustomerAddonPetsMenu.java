package com.vikingkittens.mc.customers.customer.pets;

import java.util.List;

import dev.architectury.networking.NetworkManager;
import org.jetbrains.annotations.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.customer.CustomerAddonMenu;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerLevelSettings;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsBlockEntity.PetsLevelSettings;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsDataPayload.PetRow;
import com.vikingkittens.mc.customers.economy.Economy;

public final class CustomerAddonPetsMenu extends CustomerAddonMenu {
    public static final int PAYMENT_X = 178;
    public static final int PAYMENT_Y = 22;
    private static final int PET_ACTION_START = 2;
    private static final int TOGGLE_ALL = 0;
    private static final int PERCENT_START = 1;
    private static final int PET_ROW_START = 102;

    @Nullable
    private final CustomerAddonPetsBlockEntity petsAddon;
    private final Player viewer;
    private final DataSlot automatic = DataSlot.standalone();
    private final DataSlot percentage = DataSlot.standalone();
    private List<CustomerPet.PetType> petTypes = List.of();
    private List<String> petIds = List.of();
    private boolean petsLoaded;
    private int sentLevel = -1;
    private int sentRevision = -1;
    private boolean sentAutomatic;
    @Nullable
    private CustomerAddonPetsDataPayload clientData;

    public CustomerAddonPetsMenu(int id, Inventory inventory, FriendlyByteBuf openingData) {
        this(CustomerAddonPets.MENU.get(), id, inventory, null);
        readOpeningData(openingData);
    }

    CustomerAddonPetsMenu(
            @Nullable MenuType<?> type, int id, Inventory inventory, @Nullable CustomerAddonPetsBlockEntity addon
    ) {
        super(type, id, inventory, addon);
        petsAddon = addon;
        viewer = inventory.player;
        addDataSlot(automatic);
        addDataSlot(percentage);
        for (int level = 0; level < LEVEL_COUNT; level++) {
            addPaymentSlot(level);
        }
        updateProperties();
    }

    static void writeOpeningData(FriendlyByteBuf buffer, CustomerAddonPetsBlockEntity addon) {
        int level = addon.getActiveLevel();
        buffer.writeVarInt(level);
        buffer.writeBoolean(usesAutomaticPrices(addon, level));
        buffer.writeVarInt(petPercentageForLevel(addon, level));
    }

    void readOpeningData(FriendlyByteBuf buffer) {
        setSelectedLevel(buffer.readVarInt());
        automatic.set(buffer.readBoolean() ? 1 : 0);
        percentage.set(buffer.readVarInt());
    }

    private void addPaymentSlot(int level) {
        SimpleContainer inventory = petsAddon == null
                ? new SimpleContainer(1) : petsAddon.getLevelSettings(level).paymentInventory();
        addSlot(new Slot(inventory, 0, PAYMENT_X + 1, PAYMENT_Y + 1) {
            @Override
            public boolean isActive() {
                return level == getSelectedLevel() && isInventoryNeeded();
            }

            @Override
            public boolean mayPlace(ItemStack stack) {
                return isActive();
            }

            @Override
            public boolean mayPickup(Player player) {
                return isActive();
            }
        });
    }

    @Override
    public boolean isInventoryNeeded() {
        return petsAddon == null ? automatic.get() == 0 : !usesAutomaticPrices(petsAddon, getSelectedLevel());
    }

    private static boolean usesAutomaticPrices(CustomerAddonPetsBlockEntity addon, int level) {
        CustomerSpawnerBlockEntity spawner = addon.getCustomerSpawner();
        return spawner != null && spawner.getLevelSettings(level).isAutoCost();
    }

    private static int petPercentageForLevel(CustomerAddonPetsBlockEntity addon, int level) {
        return CustomerSpawnerLevelSettings.petPercentageToPercent(addon.getLevelSettings(level).getPetPercentage());
    }

    public int getPetPercentage() {
        return percentage.get();
    }

    public boolean hasPetData() {
        return clientData != null && clientData.level() == getSelectedLevel();
    }

    public List<PetRow> getPets() {
        return hasPetData() ? clientData.pets() : List.of();
    }

    public void applyPetData(CustomerAddonPetsDataPayload payload) {
        if (petsAddon == null && payload.containerId() == containerId) {
            clientData = payload;
        }
    }

    public int toggleAllButton() {
        return buttonId(TOGGLE_ALL);
    }

    public int percentageButton(int value) {
        return buttonId(PERCENT_START + value);
    }

    public int petRowButton(int row, boolean cycleFood) {
        return buttonId(PET_ROW_START + row * 2 + (cycleFood ? 1 : 0));
    }

    private int buttonId(int action) {
        return PET_ACTION_START + action * LEVEL_COUNT + getSelectedLevel();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < PET_ACTION_START) {
            return super.clickMenuButton(player, id);
        }
        int encoded = id - PET_ACTION_START;
        if (petsAddon == null || !stillValid(player) || encoded % LEVEL_COUNT != getSelectedLevel()) {
            return false;
        }
        PetsLevelSettings settings = petsAddon.getLevelSettings(getSelectedLevel());
        int action = encoded / LEVEL_COUNT;
        if (action >= PERCENT_START && action < PET_ROW_START) {
            settings.setPetPercentage(CustomerSpawnerLevelSettings.percentToPetPercentage(action - PERCENT_START));
        } else if (!petsLoaded) {
            return false;
        } else if (action == TOGGLE_ALL) {
            boolean all = petIds.stream().allMatch(settings::isPetTypeEnabled);
            settings.setPetTypesEnabled(petIds, !all);
        } else {
            int row = (action - PET_ROW_START) / 2;
            if (row < 0 || row >= petTypes.size()) {
                return false;
            }
            CustomerPet.PetType pet = petTypes.get(row);
            if ((action - PET_ROW_START) % 2 == 1) {
                settings.cyclePetFood(pet);
            } else {
                String petId = pet.entityId();
                settings.setPetTypeEnabled(petId, !settings.isPetTypeEnabled(petId), petIds);
            }
        }
        broadcastChanges();
        return true;
    }

    private void updateProperties() {
        if (petsAddon != null) {
            int level = getSelectedLevel();
            automatic.set(usesAutomaticPrices(petsAddon, level) ? 1 : 0);
            percentage.set(petPercentageForLevel(petsAddon, level));
        }
    }

    @Override
    public void broadcastChanges() {
        updateProperties();
        super.broadcastChanges();
        if (petsAddon == null || !(viewer instanceof ServerPlayer player)) {
            return;
        }
        if (!petsLoaded && CustomerPet.arePetsLoaded(player.level())) {
            petTypes = CustomerPet.getAvailablePetTypes(player.level());
            petIds = petTypes.stream().map(CustomerPet.PetType::entityId).toList();
            petsLoaded = true;
        }
        if (!petsLoaded) {
            return;
        }
        int level = getSelectedLevel();
        PetsLevelSettings settings = petsAddon.getLevelSettings(level);
        boolean automaticPrices = automatic.get() != 0;
        if (level == sentLevel && settings.revision() == sentRevision && automaticPrices == sentAutomatic) {
            return;
        }
        List<PetRow> rows = petTypes.stream().map(pet -> {
            ItemStack food = settings.getPetFood(pet);
            ItemStack price = automaticPrices && !food.isEmpty() ? Economy.calculateItemStackCost(food) : null;
            return new PetRow(pet.name(), settings.isPetTypeEnabled(pet.entityId()), food,
                    price == null ? ItemStack.EMPTY : price);
        }).toList();
        NetworkManager.sendToPlayer(player, new CustomerAddonPetsDataPayload(containerId, level, rows));
        sentLevel = level;
        sentRevision = settings.revision();
        sentAutomatic = automaticPrices;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!isInventoryNeeded() || index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.isActive() || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int payment = PLAYER_SLOT_COUNT + getSelectedLevel();
        boolean moved = index == payment
                ? moveItemStackTo(stack, 0, PLAYER_SLOT_COUNT, true)
                : moveItemStackTo(stack, payment, payment + 1, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }
}
