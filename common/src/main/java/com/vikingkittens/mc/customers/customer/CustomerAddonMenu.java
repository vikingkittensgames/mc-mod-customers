package com.vikingkittens.mc.customers.customer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public abstract class CustomerAddonMenu extends AbstractContainerMenu {
    public static final int PREVIOUS_LEVEL = 0;
    public static final int NEXT_LEVEL = 1;
    public static final int LEVEL_COUNT = CustomerSpawnerBlockEntity.MAX_LEVELS;
    protected static final int PLAYER_SLOT_COUNT = 36;

    @Nullable
    protected final CustomerAddonBlockEntity<?> addon;
    private final DataSlot selectedLevel = DataSlot.standalone();
    private boolean playerInventoryVisible;

    protected CustomerAddonMenu(
            @Nullable MenuType<?> type, int id, Inventory inventory, @Nullable CustomerAddonBlockEntity<?> addon
    ) {
        super(type, id);
        this.addon = addon;
        if (addon != null) {
            setSelectedLevel(addon.getActiveLevel());
        }
        addDataSlot(selectedLevel);
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addPlayerSlot(inventory, 9 + row * 9 + column, 8 + column * 18, 140 + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            addPlayerSlot(inventory, column, 8 + column * 18, 198);
        }
    }

    private void addPlayerSlot(Inventory inventory, int index, int x, int y) {
        addSlot(new Slot(inventory, index, x, y) {
            @Override
            public boolean isActive() {
                return addon == null ? playerInventoryVisible : isInventoryNeeded();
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

    public int getSelectedLevel() {
        return selectedLevel.get();
    }

    protected final void setSelectedLevel(int level) {
        selectedLevel.set(level);
    }

    public boolean isInventoryNeeded() {
        return false;
    }

    public void setPlayerInventoryVisible(boolean visible) {
        playerInventoryVisible = visible;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (addon == null || !stillValid(player)) {
            return false;
        }
        int level = getSelectedLevel();
        int target = switch (id) {
            case PREVIOUS_LEVEL -> level - 1;
            case NEXT_LEVEL -> level + 1;
            default -> level;
        };
        if (target == level || target < 0 || target >= LEVEL_COUNT) {
            return false;
        }
        setSelectedLevel(target);
        broadcastChanges();
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return addon == null || Container.stillValidBlockEntity(addon, player);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < slots.size() && !slots.get(slotId).isActive()) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.isActive();
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.isActive();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
