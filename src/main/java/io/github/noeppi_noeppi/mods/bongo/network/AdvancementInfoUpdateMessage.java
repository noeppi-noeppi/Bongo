package io.github.noeppi_noeppi.mods.bongo.network;

import io.github.noeppi_noeppi.mods.bongo.util.ClientAdvancementInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.moddingx.libx.network.PacketHandler;

public record AdvancementInfoUpdateMessage(ResourceLocation id, ItemStack display, Component translation) implements CustomPacketPayload {

    public static final Type<AdvancementInfoUpdateMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bongo", "advancement_info"));
    public static final StreamCodec<RegistryFriendlyByteBuf, AdvancementInfoUpdateMessage> STREAM_CODEC = StreamCodec.of(
            AdvancementInfoUpdateMessage::encode, AdvancementInfoUpdateMessage::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, AdvancementInfoUpdateMessage message) {
        ResourceLocation.STREAM_CODEC.encode(buffer, message.id);
        ItemStack.STREAM_CODEC.encode(buffer, message.display);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buffer, message.translation);
    }

    private static AdvancementInfoUpdateMessage decode(RegistryFriendlyByteBuf buffer) {
        return new AdvancementInfoUpdateMessage(
                ResourceLocation.STREAM_CODEC.decode(buffer),
                ItemStack.STREAM_CODEC.decode(buffer),
                ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buffer)
        );
    }

    @Override
    public Type<AdvancementInfoUpdateMessage> type() {
        return TYPE;
    }

    public static class Handler extends PacketHandler<AdvancementInfoUpdateMessage> {

        public Handler() {
            super(PacketFlow.CLIENTBOUND, STREAM_CODEC, TYPE);
        }

        @Override
        public void handle(AdvancementInfoUpdateMessage message, IPayloadContext context) {
            ClientAdvancementInfo.updateAdvancementInfo(message.id, message.display, message.translation);
        }
    }
}
