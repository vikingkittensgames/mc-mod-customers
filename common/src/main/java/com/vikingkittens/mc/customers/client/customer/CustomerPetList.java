package com.vikingkittens.mc.customers.client.customer;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.client.common.LoadingWidget;

public final class CustomerPetList {
    private static final int ROW_HEIGHT = 18;
    private static final int CHECKBOX_SIZE = 10;
    private static final int FOOD_OFFSET = CHECKBOX_SIZE + 4;
    private static final int SCROLLBAR_WIDTH = 4;

    private final BooleanSupplier loaded;
    private final IntSupplier petCount;
    private final IntFunction<Entry> pet;
    private final Runnable toggleAll;
    private final IntConsumer togglePet;
    private final IntConsumer cycleFood;
    private final LoadingWidget loading =
            new LoadingWidget(Component.translatable("screen.customers.customer_spawner.loading_pets"));

    private int x;
    private int y;
    private int width;
    private int height;
    private int allWidth;
    private int scrollOffset;

    public CustomerPetList(
            BooleanSupplier loaded, IntSupplier petCount, IntFunction<Entry> pet,
            Runnable toggleAll, IntConsumer togglePet, IntConsumer cycleFood
    ) {
        this.loaded = loaded;
        this.petCount = petCount;
        this.pet = pet;
        this.toggleAll = toggleAll;
        this.togglePet = togglePet;
        this.cycleFood = cycleFood;
    }

    public void setBounds(int x, int y, int width, int height, int allWidth) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.allWidth = allWidth;
        clampScrollOffset();
    }

    public void resetScroll() {
        scrollOffset = 0;
    }

    public void render(GuiGraphics graphics, Font font) {
        if (!loaded.getAsBoolean()) {
            loading.render(graphics, font, x + width / 2, y + height / 2);
            return;
        }
        clampScrollOffset();
        int count = petCount.getAsInt();
        boolean all = count > 0;
        for (int index = 0; index < count && all; index++) {
            all = pet.apply(index).enabled();
        }
        renderCheckbox(graphics, x, y, all);
        graphics.drawString(font, Component.translatable("screen.customers.customer_spawner.all"),
                x + FOOD_OFFSET, y + (CHECKBOX_SIZE - font.lineHeight) / 2, 0x000000, false);

        int listTop = y + ROW_HEIGHT;
        int bottom = y + height;
        graphics.enableScissor(x, listTop, x + width - SCROLLBAR_WIDTH, bottom);
        for (int index = scrollOffset / ROW_HEIGHT; index < count; index++) {
            int rowY = rowTop(index);
            if (rowY >= bottom) {
                break;
            }
            Entry entry = pet.apply(index);
            renderCheckbox(graphics, x, rowY + (ROW_HEIGHT - CHECKBOX_SIZE) / 2, entry.enabled());
            graphics.renderItem(entry.food(), x + FOOD_OFFSET, rowY + 1);
            graphics.drawString(font, entry.name(), x + FOOD_OFFSET + 20,
                    rowY + (ROW_HEIGHT - font.lineHeight) / 2, 0x000000, false);
        }
        graphics.disableScissor();
        renderScrollbar(graphics, count, listTop, bottom);
    }

    private void renderScrollbar(GuiGraphics graphics, int count, int listTop, int bottom) {
        int maximum = maximumScrollOffset();
        if (maximum == 0) {
            return;
        }
        int listHeight = bottom - listTop;
        int thumbHeight = Math.min(listHeight, Math.max(12, listHeight * listHeight / (count * ROW_HEIGHT)));
        int thumbY = listTop + (listHeight - thumbHeight) * scrollOffset / maximum;
        int right = x + width;
        graphics.fill(right - SCROLLBAR_WIDTH, listTop, right, bottom, 0x66000000);
        graphics.fill(right - SCROLLBAR_WIDTH, thumbY, right, thumbY + thumbHeight, 0xFF404040);
    }

    private static void renderCheckbox(GuiGraphics graphics, int x, int y, boolean enabled) {
        graphics.fill(x, y, x + CHECKBOX_SIZE, y + CHECKBOX_SIZE, 0xFF000000);
        graphics.fill(x + 1, y + 1, x + CHECKBOX_SIZE - 1, y + CHECKBOX_SIZE - 1, 0xFFFFFFFF);
        if (enabled) {
            graphics.fill(x + 3, y + 3, x + CHECKBOX_SIZE - 3, y + CHECKBOX_SIZE - 3, 0xFF000000);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !loaded.getAsBoolean()) {
            return false;
        }
        if (mouseX >= x && mouseX < x + allWidth && mouseY >= y && mouseY < y + ROW_HEIGHT) {
            if (petCount.getAsInt() > 0) {
                toggleAll.run();
            }
            return true;
        }
        int row = getHoveredRow(mouseX, mouseY);
        if (row < 0) {
            return false;
        }
        if (isOverFood(mouseX, mouseY, row)) {
            cycleFood.accept(row);
        } else {
            togglePet.accept(row);
        }
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (!isInList(mouseX, mouseY)) {
            return false;
        }
        if (loaded.getAsBoolean()) {
            scrollOffset -= (int) Math.signum(scrollY) * ROW_HEIGHT;
            clampScrollOffset();
        }
        return true;
    }

    public void renderFoodTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        int row = getHoveredRow(mouseX, mouseY);
        if (row >= 0 && isOverFood(mouseX, mouseY, row)) {
            graphics.renderTooltip(font, pet.apply(row).food(), mouseX, mouseY);
        }
    }

    public int getHoveredRow(double mouseX, double mouseY) {
        if (!loaded.getAsBoolean() || !isInList(mouseX, mouseY) || mouseX >= x + width - SCROLLBAR_WIDTH) {
            return -1;
        }
        clampScrollOffset();
        int row = ((int) mouseY - y - ROW_HEIGHT + scrollOffset) / ROW_HEIGHT;
        return row < petCount.getAsInt() ? row : -1;
    }

    private boolean isInList(double mouseX, double mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y + ROW_HEIGHT && mouseY < y + height;
    }

    private boolean isOverFood(double mouseX, double mouseY, int row) {
        int foodX = x + FOOD_OFFSET;
        int foodY = rowTop(row) + 1;
        return mouseX >= foodX && mouseX < foodX + 16 && mouseY >= foodY && mouseY < foodY + 16;
    }

    private int rowTop(int row) {
        return y + ROW_HEIGHT + row * ROW_HEIGHT - scrollOffset;
    }

    private void clampScrollOffset() {
        scrollOffset = Mth.clamp(scrollOffset, 0, maximumScrollOffset());
    }

    private int maximumScrollOffset() {
        return Math.max(0, petCount.getAsInt() * ROW_HEIGHT - (height - ROW_HEIGHT));
    }

    public record Entry(Component name, ItemStack food, boolean enabled) {}
}
