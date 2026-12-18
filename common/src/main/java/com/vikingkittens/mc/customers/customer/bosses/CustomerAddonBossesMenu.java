package com.vikingkittens.mc.customers.customer.bosses;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.customer.CustomerAddonMenu;
import com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesBlockEntity.BossesLevelSettings;

import static com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesBlockEntity.BOSS_ROWS;
import static com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesBlockEntity.MAX_BOSSES_PER_SHIFT;

public final class CustomerAddonBossesMenu extends CustomerAddonMenu {
    public static final int BONUS_X = 173;
    public static final int BONUS_Y = 37;
    public static final int ROW_SPACING = 20;
    private static final int FIRST_EDIT = 2;
    private static final int FIRST_BOSS_ACTION = MAX_BOSSES_PER_SHIFT + 1;

    private final @Nullable CustomerAddonBossesBlockEntity bossesAddon;
    private final List<ResourceLocation> options;
    private final DataSlot bossCount = DataSlot.standalone();
    private final SimpleContainerData selection = new SimpleContainerData(BOSS_ROWS * 2);

    public CustomerAddonBossesMenu(int id, Inventory inventory, FriendlyByteBuf openingData) {
        this(CustomerAddonBosses.MENU.get(), id, inventory, null,
                openingData.readVarInt(), openingData.readList(FriendlyByteBuf::readResourceLocation));
    }

    CustomerAddonBossesMenu(MenuType<?> type, int id, Inventory inventory, CustomerAddonBossesBlockEntity addon) {
        this(type, id, inventory, addon, addon.getActiveLevel(), registeredBossTypes());
    }

    private CustomerAddonBossesMenu(
            MenuType<?> type, int id, Inventory inventory, @Nullable CustomerAddonBossesBlockEntity addon,
            int level, List<ResourceLocation> options
    ) {
        super(type, id, inventory, addon);
        bossesAddon = addon;
        this.options = List.copyOf(options);
        setSelectedLevel(level);
        setPlayerInventoryVisible(true);
        addDataSlot(bossCount);
        addDataSlots(selection);
        for (int index = 0; index < LEVEL_COUNT; index++) {
            Container bonuses = addon == null ? new SimpleContainer(BOSS_ROWS)
                    : addon.getLevelSettings(index).bonusInventory();
            for (int row = 0; row < BOSS_ROWS; row++) {
                addBonusSlot(bonuses, index, row);
            }
        }
        updateProperties();
    }

    static void writeOpeningData(FriendlyByteBuf buffer, CustomerAddonBossesBlockEntity addon) {
        buffer.writeVarInt(addon.getActiveLevel());
        buffer.writeCollection(registeredBossTypes(), FriendlyByteBuf::writeResourceLocation);
    }

    private static List<ResourceLocation> registeredBossTypes() {
        return CustomerBossRegistries.bosses().getIds().stream().sorted().toList();
    }

    private void addBonusSlot(Container bonuses, int level, int row) {
        addSlot(new Slot(bonuses, row, BONUS_X + 1, BONUS_Y + row * ROW_SPACING + 1) {
            @Override
            public boolean isActive() {
                return level == getSelectedLevel();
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
        return true;
    }

    public List<ResourceLocation> getBossOptions() {
        return options;
    }

    public int getNumBossesPerShift() {
        return bossCount.get();
    }

    /** Menu data packets carry signed shorts, so each option index uses two data slots. */
    public int getBossOption(int row) {
        int option = (selection.get(row * 2) & 0xffff) | (selection.get(row * 2 + 1) << 16);
        return option > options.size() ? -1 : option;
    }

    public int bossCountButton(int value) {
        return editButton(value);
    }

    public int bossOptionButton(int row, int option) {
        return editButton(FIRST_BOSS_ACTION + option * BOSS_ROWS + row);
    }

    private int editButton(int action) {
        return FIRST_EDIT + action * LEVEL_COUNT + getSelectedLevel();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < FIRST_EDIT) {
            return super.clickMenuButton(player, id);
        }
        int encoded = id - FIRST_EDIT;
        if (bossesAddon == null || !stillValid(player) || encoded % LEVEL_COUNT != getSelectedLevel()) {
            return false;
        }
        BossesLevelSettings settings = bossesAddon.getLevelSettings(getSelectedLevel());
        int action = encoded / LEVEL_COUNT;
        if (action < FIRST_BOSS_ACTION) {
            settings.setNumBossesPerShift(action);
        } else {
            int bossAction = action - FIRST_BOSS_ACTION;
            int option = bossAction / BOSS_ROWS;
            if (option > options.size()) {
                return false;
            }
            settings.setBossType(bossAction % BOSS_ROWS, option == 0 ? null : options.get(option - 1));
        }
        broadcastChanges();
        return true;
    }

    private void updateProperties() {
        if (bossesAddon == null) {
            return;
        }
        BossesLevelSettings settings = bossesAddon.getLevelSettings(getSelectedLevel());
        bossCount.set(settings.getNumBossesPerShift());
        for (int row = 0; row < BOSS_ROWS; row++) {
            ResourceLocation id = settings.getBossType(row);
            int index = id == null ? 0 : options.indexOf(id) + 1;
            int option = id != null && index == 0 ? -1 : index;
            selection.set(row * 2, (short) option);
            selection.set(row * 2 + 1, option >> 16);
        }
    }

    @Override
    public void broadcastChanges() {
        updateProperties();
        super.broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.isActive() || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int firstBonus = PLAYER_SLOT_COUNT + getSelectedLevel() * BOSS_ROWS;
        boolean moved = index < PLAYER_SLOT_COUNT
                ? moveItemStackTo(stack, firstBonus, firstBonus + BOSS_ROWS, false)
                : moveItemStackTo(stack, 0, PLAYER_SLOT_COUNT, true);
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
