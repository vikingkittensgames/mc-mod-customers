package com.vikingkittens.mc.customers.client.customer.bosses;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import com.vikingkittens.mc.customers.client.customer.CustomerAddonScreen;
import com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesMenu;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossProvider;
import com.vikingkittens.mc.customers.customer.bosses.CustomerBossRegistries;

import static com.vikingkittens.mc.customers.customer.bosses.CustomerAddonBossesBlockEntity.BOSS_ROWS;

public final class CustomerAddonBossesScreen extends CustomerAddonScreen<CustomerAddonBossesMenu> {
    private static final ResourceLocation BACKGROUND = texture("spawner-addon-background-5items");
    private static final Component TYPES = Component.translatable("screen.customers.customer_addon_bosses.types");
    private static final Component BONUS = Component.translatable("screen.customers.customer_addon_bosses.bonus");
    private static final Component COUNT = Component.translatable("screen.customers.customer_addon_bosses.count");
    private static final Component NONE = Component.translatable("screen.customers.customer_addon_bosses.none");
    private static final Component UNAVAILABLE =
            Component.translatable("screen.customers.customer_addon_bosses.unavailable");
    private static final int LEFT = 7;
    private static final int COUNT_Y = 20;
    private static final int COUNT_WIDTH = 20;
    private static final int BONUS_LABEL_Y = 26;
    private static final int SELECTOR_WIDTH = CustomerAddonBossesMenu.BONUS_X - LEFT - 4;
    private static final int SELECTOR_HEIGHT = 16;

    private final List<Component> options;
    private final List<CycleButton<Integer>> selectors = new ArrayList<>(BOSS_ROWS);
    private final int[] displayedOptions = new int[BOSS_ROWS];
    private EditBox bossCount;
    private boolean syncingCount;

    public CustomerAddonBossesScreen(CustomerAddonBossesMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        List<Component> labels = new ArrayList<>();
        labels.add(NONE);
        for (ResourceLocation id : menu.getBossOptions()) {
            CustomerBossProvider provider = CustomerBossRegistries.bosses().get(id);
            labels.add(provider == null ? Component.literal(id.toString()) : provider.getDisplayName());
        }
        options = List.copyOf(labels);
    }

    @Override
    protected void init() {
        super.init();
        bossCount = new EditBox(
                font, leftPos + LEFT, topPos + COUNT_Y, COUNT_WIDTH, NUMERIC_FIELD_HEIGHT, COUNT);
        bossCount.setMaxLength(2);
        bossCount.setFilter(value -> value.matches("[0-9]{0,2}"));
        bossCount.setResponder(value -> {
            if (!syncingCount && !isChangingLevel() && !value.isEmpty()) {
                send(menu.bossCountButton(Integer.parseInt(value)));
            }
        });
        addRenderableWidget(bossCount);

        selectors.clear();
        List<Integer> values = IntStream.range(0, options.size()).boxed().toList();
        for (int row = 0; row < BOSS_ROWS; row++) {
            int index = row;
            int y = CustomerAddonBossesMenu.BONUS_Y + row * CustomerAddonBossesMenu.ROW_SPACING + 1;
            CycleButton<Integer> selector = CycleButton.<Integer>builder(this::optionLabel)
                    .withValues(values)
                    .withTooltip(option -> Tooltip.create(optionLabel(option)))
                    .displayOnlyValue()
                    .create(leftPos + LEFT, topPos + y, SELECTOR_WIDTH, SELECTOR_HEIGHT, TYPES,
                            (button, option) -> send(menu.bossOptionButton(index, option)));
            selectors.add(addRenderableWidget(selector));
        }
        refreshControls();
    }

    @Override
    protected boolean isInventoryNeeded() {
        return true;
    }

    @Override
    protected ResourceLocation getBackground() {
        return BACKGROUND;
    }

    @Override
    protected ResourceLocation getIcon() {
        return texture("spawner_addon_bosses");
    }

    @Override
    protected void update() {
        super.update();
        Arrays.fill(displayedOptions, Integer.MIN_VALUE);
        if (bossCount != null) {
            bossCount.setFocused(false);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshControls();
    }

    private Component optionLabel(int option) {
        return option < 0 ? UNAVAILABLE : options.get(option);
    }

    private void refreshControls() {
        bossCount.setEditable(!isChangingLevel());
        if (!bossCount.isFocused()) {
            String value = Integer.toString(menu.getNumBossesPerShift());
            if (!value.equals(bossCount.getValue())) {
                syncingCount = true;
                bossCount.setValue(value);
                syncingCount = false;
            }
        }
        for (int row = 0; row < BOSS_ROWS; row++) {
            CycleButton<Integer> selector = selectors.get(row);
            selector.active = !isChangingLevel();
            int option = menu.getBossOption(row);
            if (displayedOptions[row] != option) {
                displayedOptions[row] = option;
                selector.setValue(option);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        int countLabelY = COUNT_Y + (NUMERIC_FIELD_HEIGHT - font.lineHeight) / 2 + 1;
        graphics.drawString(font, COUNT, LEFT + COUNT_WIDTH + 4, countLabelY, 0x000000, false);
        graphics.drawString(font, BONUS, CustomerAddonBossesMenu.BONUS_X - 8, BONUS_LABEL_Y, 0x000000, false);
    }
}
