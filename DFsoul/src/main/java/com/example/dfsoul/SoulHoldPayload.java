package com.example.dfsoul;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;

/** Клиент сообщает серверу: клавиша «вытащить душу» нажата или отпущена. */
public record SoulHoldPayload(boolean holding) implements CustomPayload {
    public static final CustomPayload.Id<SoulHoldPayload> ID = new CustomPayload.Id<>(SoulMod.id("soul_hold"));
    public static final PacketCodec<RegistryByteBuf, SoulHoldPayload> CODEC =
            PacketCodecs.BOOL.xmap(SoulHoldPayload::new, SoulHoldPayload::holding).cast();

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
