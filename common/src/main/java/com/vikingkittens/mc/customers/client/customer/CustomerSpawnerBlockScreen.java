package com.vikingkittens.mc.customers.client.customer;

import java.util.List;
import java.util.stream.IntStream;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.client.common.AppearanceListWidget;
import com.vikingkittens.mc.customers.client.common.IconsScaleControl;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockEntity;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockMenu;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerLevelSettings;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerMode;

public class CustomerSpawnerBlockScreen extends AbstractContainerScreen<CustomerSpawnerBlockMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Customers.MODID,
            "textures/gui/customer_spawner_ui.png"
    );
    private static final ResourceLocation AUTO_COST_TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Customers.MODID,
            "textures/gui/customer_spawner_ui_auto.png"
    );
    private static final int TEXTURE_WIDTH = 288;
    private static final int TITLE_X = 24;
    private static final int TITLE_Y = 6;
    private static final int INCREMENT_LEVEL_BUTTON_X = 245;
    private static final int TITLE_MAX_WIDTH = INCREMENT_LEVEL_BUTTON_X - TITLE_X - 4;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int APPEARANCE_LIST_X = 177;
    private static final int APPEARANCE_LIST_Y = 101;
    private static final int APPEARANCE_LIST_WIDTH = 99;
    private static final int APPEARANCE_LIST_HEIGHT = 113;
    private static final int MAX_CUSTOMERS_X = 177;
    private static final int PET_PERCENTAGE_X = 200;
    private static final int PET_PERCENT_SIGN_X = 229;
    private static final int PET_PANEL_SHIFT = 90;
    private static final int PET_PANEL_GAP = 2;
    private static final int PET_PANEL_WIDTH = 140;
    private static final int PET_PANEL_HEIGHT = 222;
    private static final int PET_PANEL_TITLE_X = 8;
    private static final int PET_PANEL_TITLE_Y = 8;
    private static final int PET_PANEL_LIST_X = 8;
    private static final int PET_PANEL_ALL_Y = 24;
    private static final int PET_PANEL_LIST_WIDTH = 124;
    private static final int PET_PANEL_LIST_HEIGHT = 190;
    private static final int AVOID_LABEL_X = 241;
    private static final int AVOID_ICON_X = 252;
    private static final int AVOID_ICON_Y = 65;
    private static final int MANUAL_COST_TOGGLE_X = 156;
    private static final int MANUAL_COST_Y = 126;
    private static final int MANUAL_COST_TOGGLE_SIZE = 12;
    private static final ResourceLocation ARROW_LEFT = texture("arrow_left");
    private static final ResourceLocation ARROW_LEFT_PRESSED = texture("arrow_left_pressed");
    private static final ResourceLocation ARROW_RIGHT = texture("arrow_right");
    private static final ResourceLocation ARROW_RIGHT_PRESSED = texture("arrow_right_pressed");
    private static final ResourceLocation HALFSTAR_SMALL = texture("halfstar_small");
    private static final ResourceLocation NOSTAR_SMALL = texture("nostar_small");
    private static final ResourceLocation STAR_SMALL = texture("star_small");
    private static final ResourceLocation PET_PANEL = texture("pet-panel");
    private static final ResourceLocation MANUAL_COST = texture("cost");
    private static final ResourceLocation AUTOMATIC_COST = texture("costauto");
    private static final ResourceLocation LOCK_SMALL = texture("lock_small");
    private final CustomerPetList petList;
    private ModeButton modeButton;
    private TextureButton decrementLevelButton;
    private TextureButton incrementLevelButton;
    private IconsScaleControl requiredStars;
    private EditBox maxCustomers;
    private EditBox petPercentage;
    private boolean petPanelOpen;
    private int lastSelectedLevel;
    private ManualCostButton manualCostButton;

    public CustomerSpawnerBlockScreen(
            CustomerSpawnerBlockMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title);
        imageWidth = TEXTURE_WIDTH;
        imageHeight = 222;
        inventoryLabelY = 128;
        petList = new CustomerPetList(
                menu::arePetsLoaded,
                () -> menu.getPetTypes().size(),
                row -> new CustomerPetList.Entry(
                        menu.getPetTypeName(row), menu.getPetTypeFood(row), menu.isPetTypeEnabled(row)),
                () -> send(menu.petTypesAllButtonId()),
                row -> send(menu.petTypeButtonId(row)),
                row -> send(menu.petTypeFoodButtonId(row))
        );
    }

    @Override
    protected void init() {
        super.init();
        CustomerPayloadClientHandlers.applyPendingSpawnerPetData(menu);
        if (petPanelOpen) {
            leftPos -= PET_PANEL_SHIFT;
        }
        menu.setPetFoodCostSlotVisible(petPanelOpen);
        petList.setBounds(getPetPanelX() + PET_PANEL_LIST_X, topPos + PET_PANEL_ALL_Y,
                PET_PANEL_LIST_WIDTH, PET_PANEL_LIST_HEIGHT, PET_PANEL_LIST_WIDTH);
        lastSelectedLevel = menu.getSelectedLevel();
        manualCostButton = addRenderableWidget(new ManualCostButton(
                leftPos + MANUAL_COST_TOGGLE_X,
                topPos + MANUAL_COST_Y
        ));
        modeButton = addRenderableWidget(new ModeButton(
                leftPos + imageWidth - 22,
                topPos + 6
        ));
        decrementLevelButton = addRenderableWidget(new TextureButton(
                leftPos + 4,
                topPos + 4,
                ARROW_LEFT,
                ARROW_LEFT_PRESSED,
                menu.decrementLevelButtonId()
        ));
        incrementLevelButton = addRenderableWidget(new TextureButton(
                leftPos + INCREMENT_LEVEL_BUTTON_X,
                topPos + 4,
                ARROW_RIGHT,
                ARROW_RIGHT_PRESSED,
                menu.incrementLevelButtonId()
        ));
        requiredStars = addRenderableWidget(new IconsScaleControl(
                leftPos + 177,
                topPos + 29,
                STAR_SMALL,
                HALFSTAR_SMALL,
                NOSTAR_SMALL,
                16,
                16,
                5,
                CustomerSpawnerLevelSettings.MINIMUM_REQUIRED_STARS,
                CustomerSpawnerLevelSettings.MAXIMUM_REQUIRED_STARS,
                0.5F,
                menu.getRequiredStars(),
                value -> send(menu.requiredStarsButtonId(value))
        ));
        maxCustomers = new EditBox(
                font,
                leftPos + MAX_CUSTOMERS_X,
                topPos + 65,
                20,
                18,
                Component.translatable(
                        "screen.customers.customer_spawner.max_customers"
                )
        );
        maxCustomers.setMaxLength(2);
        maxCustomers.setFilter(
                CustomerSpawnerBlockMenu::isValidMaxCustomersText
        );
        maxCustomers.setValue(Integer.toString(menu.getMaxCustomers()));
        maxCustomers.setResponder(value -> {
            if (!value.isEmpty()) {
                send(menu.maxCustomersButtonId(Integer.parseInt(value)));
            }
        });
        addRenderableWidget(maxCustomers);
        petPercentage = new EditBox(
                font,
                leftPos + PET_PERCENTAGE_X,
                topPos + 65,
                26,
                18,
                Component.translatable(
                        "screen.customers.customer_spawner.pets"
                )
        );
        petPercentage.setMaxLength(3);
        petPercentage.setFilter(
                CustomerSpawnerBlockMenu::isValidPetPercentageText
        );
        petPercentage.setValue(Integer.toString(menu.getPetPercentagePercent()));
        petPercentage.setResponder(value -> {
            if (!value.isEmpty()) {
                send(menu.petPercentageButtonId(Integer.parseInt(value)));
            }
        });
        addRenderableWidget(petPercentage);

        addRenderableWidget(new AppearanceListWidget(
                font,
                leftPos + APPEARANCE_LIST_X,
                topPos + APPEARANCE_LIST_Y,
                APPEARANCE_LIST_WIDTH,
                APPEARANCE_LIST_HEIGHT,
                Component.translatable("screen.customers.customer_spawner.appearance"),
                appearanceNames(),
                menu::isAppearanceEnabled,
                index -> send(menu.appearanceButtonId(index))
        ));
    }

    @Override
    protected void containerTick() {
        manualCostButton.visible = menu.isEconomyEnabled() && !menu.isForceAutoCost();
        modeButton.setMode(menu.getSpawnerMode());
        decrementLevelButton.visible = menu.getSelectedLevel() > 0;
        incrementLevelButton.visible =
                menu.getSelectedLevel() < CustomerSpawnerBlockEntity.MAX_LEVELS - 1;
        requiredStars.setValue(menu.getRequiredStars());
        String synchronizedMaxCustomers =
                Integer.toString(menu.getMaxCustomers());
        if (
                !maxCustomers.isFocused()
                        && !maxCustomers.getValue()
                                .equals(synchronizedMaxCustomers)
        ) {
            maxCustomers.setValue(synchronizedMaxCustomers);
        }
        String synchronizedPetPercentage =
                Integer.toString(menu.getPetPercentagePercent());
        if (
                !petPercentage.isFocused()
                        && !petPercentage.getValue()
                                .equals(synchronizedPetPercentage)
        ) {
            petPercentage.setValue(synchronizedPetPercentage);
        }

        if (lastSelectedLevel != menu.getSelectedLevel()) {
            lastSelectedLevel = menu.getSelectedLevel();
            petList.resetScroll();
        }
    }

    @Override
    protected void renderBg(
            GuiGraphics graphics,
            float partialTick,
            int mouseX,
            int mouseY
    ) {
        graphics.blit(
                menu.usesAutomaticCost() ? AUTO_COST_TEXTURE : TEXTURE,
                leftPos,
                topPos,
                0.0F,
                0.0F,
                imageWidth,
                imageHeight,
                TEXTURE_WIDTH,
                TEXTURE_HEIGHT
        );
        if (petPanelOpen) {
            graphics.blit(
                    PET_PANEL,
                    getPetPanelX(),
                    topPos,
                    0,
                    0,
                    PET_PANEL_WIDTH,
                    PET_PANEL_HEIGHT,
                    PET_PANEL_WIDTH,
                    PET_PANEL_HEIGHT
            );
        }
    }

    @Override
    protected void renderLabels(
            GuiGraphics graphics,
            int mouseX,
            int mouseY
    ) {
        Component heading = Component.translatable(
                "screen.customers.customer_spawner.title",
                title,
                menu.getSpawnerMode().getTitle(),
                menu.getSelectedLevel() + 1
        );
        int headingWidth = font.width(heading);
        if (headingWidth > TITLE_MAX_WIDTH) {
            float scale = (float) TITLE_MAX_WIDTH / headingWidth;
            graphics.pose().pushPose();
            graphics.pose().translate(TITLE_X, TITLE_Y, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(font, heading, 0, 0, 0x404040, false);
            graphics.pose().popPose();
        } else {
            graphics.drawString(font, heading, TITLE_X, TITLE_Y, 0x404040, false);
        }
        if (menu.hasAvoidBlock()) {
            graphics.drawString(
                    font,
                    Component.translatable("screen.customers.customer_spawner.avoid"),
                    AVOID_LABEL_X,
                    53,
                    0x404040,
                    false
            );
            graphics.renderItem(menu.getAvoidBlockItem(), AVOID_ICON_X, AVOID_ICON_Y);
        }
        graphics.drawString(
                font,
                Component.translatable("container.inventory"),
                8,
                inventoryLabelY,
                0x404040,
                false
        );
        graphics.drawString(
                font,
                Component.translatable(
                        "screen.customers.customer_spawner.stars_required"
                ),
                177,
                17,
                0x404040,
                false
        );
        graphics.drawString(
                font,
                Component.translatable(
                        "screen.customers.customer_spawner.max"
                ),
                MAX_CUSTOMERS_X,
                53,
                0x404040,
                false
        );
        Component petsLabel = Component.translatable(
                "screen.customers.customer_spawner.pets"
        );
        graphics.drawString(
                font,
                petsLabel,
                PET_PERCENTAGE_X,
                53,
                0x404040,
                false
        );
        graphics.fill(
                PET_PERCENTAGE_X,
                62,
                PET_PERCENTAGE_X + font.width(petsLabel),
                63,
                0xFF404040
        );
        graphics.drawString(
                font,
                "%",
                PET_PERCENT_SIGN_X,
                70,
                0x404040,
                false
        );
        graphics.drawString(
                font,
                Component.translatable(
                        "screen.customers.customer_spawner.appearance"
                ),
                177,
                89,
                0x404040,
                false
        );
    }

    @Override
    public void render(
            GuiGraphics graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderAutomaticCosts(graphics);
        renderPetPanel(graphics);
        renderInventoryLocks(graphics);
        renderTooltip(graphics, mouseX, mouseY);
        renderAutomaticCostTooltip(graphics, mouseX, mouseY);
        renderAvoidBlockTooltip(graphics, mouseX, mouseY);
        if (petPanelOpen) {
            petList.renderFoodTooltip(graphics, font, mouseX, mouseY);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 && petPanelOpen) {
            petPanelOpen = false;
            petList.resetScroll();
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isHoveringPetsLabel(mouseX, mouseY)) {
            petPanelOpen = !petPanelOpen;
            petList.resetScroll();
            rebuildWidgets();
            return true;
        }
        if (petPanelOpen && petList.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (petPanelOpen && petList.mouseScrolled(mouseX, mouseY, scrollY)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void renderAvoidBlockTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.hasAvoidBlock()
                || mouseX < leftPos + AVOID_ICON_X
                || mouseX >= leftPos + AVOID_ICON_X + 16
                || mouseY < topPos + AVOID_ICON_Y
                || mouseY >= topPos + AVOID_ICON_Y + 16) {
            return;
        }
        ItemStack avoidBlockItem = menu.getAvoidBlockItem();
        graphics.renderTooltip(font, avoidBlockItem, mouseX, mouseY);
    }

    private List<Component> appearanceNames() {
        return IntStream.range(0, menu.getAppearanceIds().size())
                .mapToObj(menu::getAppearanceName)
                .toList();
    }

    private void renderAutomaticCosts(GuiGraphics graphics) {
        if (!menu.usesAutomaticCost()) {
            return;
        }
        for (int row = 0; row < 6; row++) {
            ItemStack cost = menu.getAutomaticCost(row);
            if (!cost.isEmpty()) {
                int x = leftPos + CustomerSpawnerBlockMenu.getContainerSlotX(8);
                int y = topPos + 18 + row * 18;
                graphics.renderItem(cost, x, y);
                graphics.renderItemDecorations(font, cost, x, y);
            }
        }
    }

    private void renderInventoryLocks(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 300.0F);
        for (int row = 0; row < 6; row++) {
            for (int column = 0; column < 9; column++) {
                int slot = column + row * 9;
                if (menu.isInventoryLocked(slot)) {
                    graphics.blit(
                            LOCK_SMALL,
                            leftPos + CustomerSpawnerBlockMenu.getContainerSlotX(column) + 8,
                            topPos + 18 + row * 18,
                            0,
                            0,
                            8,
                            8,
                            8,
                            8
                    );
                }
            }
        }
        if (petPanelOpen && menu.isInventoryLocked(CustomerSpawnerLevelSettings.PET_FOOD_COST_SLOT)) {
            graphics.blit(LOCK_SMALL, leftPos + 416, topPos + 4, 0, 0, 8, 8, 8, 8);
        }
        graphics.pose().popPose();
    }

    private void renderAutomaticCostTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!menu.usesAutomaticCost()) {
            return;
        }
        int x = leftPos + CustomerSpawnerBlockMenu.getContainerSlotX(8);
        for (int row = 0; row < 6; row++) {
            int y = topPos + 18 + row * 18;
            ItemStack cost = menu.getAutomaticCost(row);
            if (!cost.isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                graphics.renderTooltip(font, cost, mouseX, mouseY);
                return;
            }
        }
    }

    private void renderPetPanel(GuiGraphics graphics) {
        if (!petPanelOpen) {
            return;
        }
        int panelX = getPetPanelX();
        graphics.drawString(
                font,
                Component.translatable("screen.customers.customer_spawner.pets"),
                panelX + PET_PANEL_TITLE_X,
                topPos + PET_PANEL_TITLE_Y,
                0x404040,
                false
        );
        petList.render(graphics, font);
    }

    private boolean isHoveringPetsLabel(double mouseX, double mouseY) {
        Component petsLabel = Component.translatable("screen.customers.customer_spawner.pets");
        return mouseX >= leftPos + PET_PERCENTAGE_X &&
                mouseX < leftPos + PET_PERCENTAGE_X + font.width(petsLabel) &&
                mouseY >= topPos + 53 &&
                mouseY < topPos + 64;
    }

    private int getPetPanelX() {
        return leftPos + imageWidth + PET_PANEL_GAP;
    }

    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(
                Customers.MODID,
                "textures/gui/" + name + ".png"
        );
    }

    private static ResourceLocation modeTexture(CustomerSpawnerMode mode) {
        return texture("mode_" + mode.getSerializedName());
    }

    private class ModeButton extends AbstractButton {
        private CustomerSpawnerMode mode = menu.getSpawnerMode();

        private ModeButton(int x, int y) {
            super(x, y, 16, 16, menu.getSpawnerMode().getTitle());
        }

        private void setMode(CustomerSpawnerMode mode) {
            this.mode = mode;
            setMessage(mode.getTitle());
        }

        @Override
        public void onPress() {
            CustomerSpawnerMode[] modes = CustomerSpawnerMode.values();
            setMode(modes[(mode.ordinal() + 1) % modes.length]);
            send(menu.modeButtonId(mode));
        }

        @Override
        protected void renderWidget(
                GuiGraphics graphics,
                int mouseX,
                int mouseY,
                float partialTick
        ) {
            graphics.blit(
                    modeTexture(mode),
                    getX(),
                    getY(),
                    0,
                    0,
                    16,
                    16,
                    16,
                    16
            );
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private class ManualCostButton extends AbstractButton {
        private ManualCostButton(int x, int y) {
            super(x, y, MANUAL_COST_TOGGLE_SIZE, MANUAL_COST_TOGGLE_SIZE, Component.literal("$"));
        }

        @Override
        public void onPress() {
            send(menu.autoCostButtonId());
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.blit(
                    menu.isAutoCost() ? AUTOMATIC_COST : MANUAL_COST,
                    getX(),
                    getY(),
                    0,
                    0,
                    MANUAL_COST_TOGGLE_SIZE,
                    MANUAL_COST_TOGGLE_SIZE,
                    MANUAL_COST_TOGGLE_SIZE,
                    MANUAL_COST_TOGGLE_SIZE
            );
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }

    private class TextureButton extends AbstractButton {
        private final ResourceLocation texture;
        private final ResourceLocation pressedTexture;
        private final int buttonId;

        private TextureButton(
                int x,
                int y,
                ResourceLocation texture,
                ResourceLocation pressedTexture,
                int buttonId
        ) {
            super(x, y, 12, 12, Component.empty());
            this.texture = texture;
            this.pressedTexture = pressedTexture;
            this.buttonId = buttonId;
        }

        @Override
        public void onPress() {
            send(buttonId);
        }

        @Override
        protected void renderWidget(
                GuiGraphics graphics,
                int mouseX,
                int mouseY,
                float partialTick
        ) {
            ResourceLocation buttonTexture = isHoveredOrFocused()
                    ? pressedTexture
                    : texture;
            graphics.blit(
                    buttonTexture,
                    getX(),
                    getY(),
                    0,
                    0,
                    12,
                    12,
                    12,
                    12
            );
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {}
    }
}
