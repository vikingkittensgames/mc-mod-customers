package com.vikingkittens.mc.customers.client.customer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.customer.CustomerAddonMenu;

public abstract class CustomerAddonScreen<M extends CustomerAddonMenu> extends AbstractContainerScreen<M> {
    protected static final int NUMERIC_FIELD_HEIGHT = 15;

    private static final int GUI_WIDTH = 200;
    private static final int GUI_HEIGHT = 222;
    private static final int LEVEL_CENTER_X = 164;
    private static final ResourceLocation BLANK = texture("spawner-addon-background-blank");
    private static final ResourceLocation INVENTORY = texture("spawner-addon-background-inventory");

    private ResourceLocation background;
    private Component addonTitle;
    private AbstractButton previousLevel;
    private AbstractButton nextLevel;
    private int displayedLevel;
    private int requestedLevel = -1;
    private boolean inventoryVisible;

    protected CustomerAddonScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = GUI_WIDTH;
        imageHeight = GUI_HEIGHT;
    }

    @Override
    protected void init() {
        super.init();
        previousLevel = addRenderableWidget(new LevelArrow(133, "left", CustomerAddonMenu.PREVIOUS_LEVEL,
                Component.translatable("screen.customers.customer_addon.previous_level")));
        nextLevel = addRenderableWidget(new LevelArrow(183, "right", CustomerAddonMenu.NEXT_LEVEL,
                Component.translatable("screen.customers.customer_addon.next_level")));
        update();
    }

    protected boolean isInventoryNeeded() {
        return false;
    }

    protected ResourceLocation getBackground() {
        return isInventoryNeeded() ? INVENTORY : BLANK;
    }

    protected ResourceLocation getIcon() {
        return ResourceLocation.withDefaultNamespace("textures/item/emerald.png");
    }

    @Override
    public Component getTitle() {
        return title;
    }

    protected void update() {
        displayedLevel = menu.getSelectedLevel();
        if (displayedLevel == requestedLevel) {
            requestedLevel = -1;
        }
        inventoryVisible = isInventoryNeeded();
        background = getBackground();
        addonTitle = getTitle();
        menu.setPlayerInventoryVisible(inventoryVisible);
        previousLevel.active = !isChangingLevel() && displayedLevel > 0;
        nextLevel.active = !isChangingLevel() && displayedLevel + 1 < CustomerAddonMenu.LEVEL_COUNT;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (displayedLevel != menu.getSelectedLevel() || inventoryVisible != isInventoryNeeded()) {
            update();
        }
    }

    protected boolean isChangingLevel() {
        return requestedLevel >= 0;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return isChangingLevel() || super.mouseClicked(mouseX, mouseY, button);
    }

    protected void send(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(background, leftPos, topPos, 0, 0, imageWidth, imageHeight, GUI_WIDTH, GUI_HEIGHT);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.blit(getIcon(), 2, 2, 0, 0, 16, 16, 16, 16);
        graphics.drawString(font, addonTitle, 23, 7, 0x000000, false);
        Component level = Component.translatable("screen.customers.customer_addon.level", displayedLevel + 1);
        graphics.drawString(font, level, LEVEL_CENTER_X - font.width(level) / 2, 7, 0x000000, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    protected static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Customers.MODID, "textures/gui/" + name + ".png");
    }

    private final class LevelArrow extends AbstractButton {
        private final ResourceLocation normal;
        private final ResourceLocation pressed;
        private final int button;

        private LevelArrow(int x, String direction, int button, Component name) {
            super(CustomerAddonScreen.this.leftPos + x, CustomerAddonScreen.this.topPos + 4, 12, 12, name);
            normal = texture("arrow_" + direction);
            pressed = texture("arrow_" + direction + "_pressed");
            this.button = button;
        }

        @Override
        public void onPress() {
            requestedLevel = displayedLevel + (button == CustomerAddonMenu.PREVIOUS_LEVEL ? -1 : 1);
            send(button);
            update();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.blit(isHoveredOrFocused() && active ? pressed : normal, getX(), getY(), 0, 0, 12, 12, 12, 12);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
            defaultButtonNarrationText(narration);
        }
    }
}
