package com.vikingkittens.mc.customers.compatability;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import com.vikingkittens.mc.customers.MinecraftTestBootstrap;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
class PlayerCUtilsTest {
    @BeforeAll
    static void bootstrapMinecraft() {
        MinecraftTestBootstrap.bootstrap();
    }
    @Test
    void sendsSystemMessage() {
        Player player = mock(Player.class);
        Component message = Component.literal("System");

        PlayerCUtils.sendSystemMessage(player, message);

        verify(player).sendSystemMessage(message);
    }
    @Test
    void sendsActionBarMessage() {
        Player player = mock(Player.class);
        Component message = Component.literal("Action");

        PlayerCUtils.sendActionBarMessage(player, message);

        verify(player).displayClientMessage(message, true);
    }
    @Test
    void sendsStyledTitleWithTiming() {
        ServerPlayer player = mock(ServerPlayer.class);
        player.connection = mock(ServerGamePacketListenerImpl.class);
        Component title = Component.literal("Boss").withStyle(style -> style.withBold(true));

        PlayerCUtils.sendTitle(player, title, 10, 130, 10);

        verify(player.connection).send(argThat(packet ->
                packet instanceof ClientboundSetTitlesAnimationPacket timing &&
                        timing.getFadeIn() == 10 && timing.getStay() == 130 && timing.getFadeOut() == 10));
        verify(player.connection).send(argThat(packet ->
                packet instanceof ClientboundSetTitleTextPacket titlePacket && titlePacket.text() == title));
    }
    @Test
    void playsSoundById() {
        ServerPlayer player = mock(ServerPlayer.class);
        ResourceLocation soundId = ResourceLocation.withDefaultNamespace("entity.experience_orb.pickup");
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(soundId);

        PlayerCUtils.sendSound(player, soundId);

        verify(player).playNotifySound(sound, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
    @Test
    void getsServerLevel() {
        ServerPlayer player = mock(ServerPlayer.class);
        ServerLevel level = mock(ServerLevel.class);
        when(player.serverLevel()).thenReturn(level);

        assertSame(level, PlayerCUtils.getServerLevel(player));
    }
}
