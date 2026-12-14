package com.vikingkittens.mc.customers.client.customer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CustomerPetListTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }

    @Test
    void sharesHitTestingAndClampsScrollingWhenTheListResizes() {
        AtomicBoolean loaded = new AtomicBoolean();
        List<String> actions = new ArrayList<>();
        CustomerPetList list = new CustomerPetList(
                loaded::get,
                () -> 4,
                row -> new CustomerPetList.Entry(Component.literal("Pet " + row), ItemStack.EMPTY, true),
                () -> actions.add("all"),
                row -> actions.add("toggle " + row),
                row -> actions.add("food " + row)
        );
        list.setBounds(10, 20, 100, 54, 45);

        assertFalse(list.mouseClicked(12, 22, 0));
        assertEquals(-1, list.getHoveredRow(25, 41));
        assertTrue(list.mouseScrolled(25, 41, -1));
        assertTrue(actions.isEmpty());

        loaded.set(true);
        assertTrue(list.mouseClicked(12, 22, 0));
        assertTrue(list.mouseClicked(12, 41, 0));
        assertTrue(list.mouseClicked(25, 41, 0));
        assertFalse(list.mouseClicked(60, 22, 0));
        assertFalse(list.mouseClicked(25, 74, 0));
        assertEquals(List.of("all", "toggle 0", "food 0"), actions);

        assertTrue(list.mouseScrolled(25, 41, -1));
        assertEquals(1, list.getHoveredRow(25, 41));
        list.setBounds(10, 20, 100, 108, 45);
        assertEquals(0, list.getHoveredRow(25, 41));
    }
}
