package com.vikingkittens.mc.customers.client.customer.pets;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.Customers;
import com.vikingkittens.mc.customers.client.customer.CustomerAddonScreen;
import com.vikingkittens.mc.customers.client.customer.CustomerPetList;
import com.vikingkittens.mc.customers.customer.CustomerSpawnerBlockMenu;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsDataPayload.PetRow;
import com.vikingkittens.mc.customers.customer.pets.CustomerAddonPetsMenu;

public final class CustomerAddonPetsScreen extends CustomerAddonScreen<CustomerAddonPetsMenu> {
    private static final ResourceLocation COST_ITEM = texture("spawner-addon-background-cost-item");
    private static final Component CHANCE = Component.translatable("screen.customers.customer_addon.pet_chance");
    private static final int LIST_LEFT = 7;
    private static final int LIST_WIDTH = 166;
    private static final int ALL_Y = 22;
    private static final int ALL_WIDTH = 55;

    private final CustomerPetList petList;
    private EditBox chance;
    private int lastLevel = -1;
    private boolean updatingChance;

    public CustomerAddonPetsScreen(CustomerAddonPetsMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        petList = new CustomerPetList(
                menu::hasPetData,
                () -> menu.getPets().size(),
                row -> {
                    PetRow pet = menu.getPets().get(row);
                    return new CustomerPetList.Entry(pet.name(), pet.food(), pet.enabled());
                },
                () -> send(menu.toggleAllButton()),
                row -> send(menu.petRowButton(row, false)),
                row -> send(menu.petRowButton(row, true))
        );
    }

    @Override
    protected void init() {
        super.init();
        chance = new EditBox(font, leftPos + 136, topPos + ALL_Y, 27, 15, CHANCE);
        chance.setMaxLength(3);
        chance.setFilter(CustomerSpawnerBlockMenu::isValidPetPercentageText);
        chance.setResponder(value -> {
            if (!updatingChance && !isChangingLevel() && !value.isEmpty()) {
                send(menu.percentageButton(Integer.parseInt(value)));
            }
        });
        addRenderableWidget(chance);
        syncChance();
    }

    @Override
    protected ResourceLocation getIcon() {
        return ResourceLocation.fromNamespaceAndPath(Customers.MODID, "textures/item/advancement_icon_dog.png");
    }

    @Override
    public Component getTitle() {
        return Component.translatable("screen.customers.customer_addon_pets");
    }

    @Override
    protected boolean isInventoryNeeded() {
        return menu.isInventoryNeeded();
    }

    @Override
    protected ResourceLocation getBackground() {
        return isInventoryNeeded() ? COST_ITEM : super.getBackground();
    }

    @Override
    protected void update() {
        super.update();
        int listBottom = isInventoryNeeded() ? 135 : 214;
        petList.setBounds(leftPos + LIST_LEFT, topPos + ALL_Y, LIST_WIDTH, listBottom - ALL_Y, ALL_WIDTH);
        if (lastLevel != menu.getSelectedLevel()) {
            lastLevel = menu.getSelectedLevel();
            petList.resetScroll();
            if (chance != null) {
                chance.setFocused(false);
                syncChance();
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!chance.isFocused()) {
            syncChance();
        }
    }

    private void syncChance() {
        String value = Integer.toString(menu.getPetPercentage());
        if (!value.equals(chance.getValue())) {
            updatingChance = true;
            chance.setValue(value);
            updatingChance = false;
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        graphics.drawString(font, CHANCE, 132 - font.width(CHANCE), ALL_Y + 4, 0x000000, false);
        graphics.drawString(font, "%", 166, ALL_Y + 4, 0x000000, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        petList.render(graphics, font);
        petList.renderFoodTooltip(graphics, font, mouseX, mouseY);
        if (!isInventoryNeeded()) {
            renderAutomaticPrice(graphics, mouseX, mouseY, menu.getPets(), petList.getHoveredRow(mouseX, mouseY));
        }
    }

    private void renderAutomaticPrice(GuiGraphics graphics, int mouseX, int mouseY, List<PetRow> pets, int row) {
        ItemStack price = row >= 0 ? pets.get(row).automaticPrice() : pets.stream()
                .filter(PetRow::enabled).map(PetRow::automaticPrice).filter(stack -> !stack.isEmpty())
                .findFirst().orElse(ItemStack.EMPTY);
        int x = leftPos + CustomerAddonPetsMenu.PAYMENT_X + 1;
        int y = topPos + CustomerAddonPetsMenu.PAYMENT_Y + 1;
        graphics.renderItem(price, x, y);
        graphics.renderItemDecorations(font, price, x, y);
        if (!price.isEmpty() && mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            graphics.renderTooltip(font, price, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return (!isChangingLevel() && petList.mouseClicked(mouseX, mouseY, button)) ||
                super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return petList.mouseScrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
