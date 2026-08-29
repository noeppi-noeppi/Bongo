package io.github.noeppi_noeppi.mods.bongo.network;

import io.github.noeppi_noeppi.mods.bongo.Bongo;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.moddingx.libx.network.PacketHandler;

import java.util.Objects;

public record BongoUpdateMessage(CompoundTag bongoData, BongoMessageType bongoMessageType) implements CustomPacketPayload {

    public static final Type<BongoUpdateMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bongo", "update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BongoUpdateMessage> STREAM_CODEC = StreamCodec.of(
            BongoUpdateMessage::encode, BongoUpdateMessage::decode
    );

    public static BongoUpdateMessage create(Bongo bongo, HolderLookup.Provider registries) {
        return create(bongo, registries, BongoMessageType.GENERIC);
    }

    public static BongoUpdateMessage create(Bongo bongo, HolderLookup.Provider registries, BongoMessageType messageType) {
        return new BongoUpdateMessage(bongo.save(new CompoundTag(), registries), messageType);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, BongoUpdateMessage message) {
        buffer.writeNbt(message.bongoData);
        buffer.writeEnum(message.bongoMessageType);
    }

    private static BongoUpdateMessage decode(RegistryFriendlyByteBuf buffer) {
        return new BongoUpdateMessage(Objects.requireNonNull(buffer.readNbt()), buffer.readEnum(BongoMessageType.class));
    }

    @Override
    public Type<BongoUpdateMessage> type() {
        return TYPE;
    }

    public static class Handler extends PacketHandler<BongoUpdateMessage> {

        public Handler() {
            super(PacketFlow.CLIENTBOUND, STREAM_CODEC, TYPE);
        }

        @Override
        public void handle(BongoUpdateMessage message, IPayloadContext context) {
            context.enqueueWork(() -> {
                Bongo bongo = new Bongo();
                bongo.load(message.bongoData, context.player().registryAccess());
                Bongo.updateClient(bongo, message.bongoMessageType);
            });
        }
    }
}
