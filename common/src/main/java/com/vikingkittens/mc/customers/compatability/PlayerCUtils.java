package com.vikingkittens.mc.customers.compatability;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Provides version-compatible player messaging and level access.
 */
public final class PlayerCUtils {
    private PlayerCUtils() {
    }
    public static void sendSystemMessage(
            Player player,
            Component message
    ) {
        player.sendSystemMessage(message);
    }
    public static void sendActionBarMessage(
            Player player,
            Component message
    ) {
        player.displayClientMessage(message, true);
    }
    public static void sendTitle(ServerPlayer player, Component title, int fadeIn, int stay, int fadeOut) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
    }
    public static void sendSound(ServerPlayer player, ResourceLocation soundId) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(soundId);
        if (sound != null) {
            player.playNotifySound(sound, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }
    public static ServerLevel getServerLevel(ServerPlayer player) {
        return player.serverLevel();
    }
    public static void closeContainer(Player player) {
        player.closeContainer();
    }
}
