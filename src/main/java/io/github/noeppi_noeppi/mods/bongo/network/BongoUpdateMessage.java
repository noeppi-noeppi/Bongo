package io.github.noeppi_noeppi.mods.bongo.network;

import io.github.noeppi_noeppi.mods.bongo.Bongo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.moddingx.libx.network.PacketHandler;

import java.util.Objects;

public record BongoUpdateMessage(Bongo bongo, BongoMessageType bongoMessageType) implements CustomPacketPayload {

    public static final Type<BongoUpdateMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("bongo", "update"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BongoUpdateMessage> STREAM_CODEC = StreamCodec.of(
            BongoUpdateMessage::encode, BongoUpdateMessage::decode
    );

    public BongoUpdateMessage(Bongo bongo) {
        this(bongo, BongoMessageType.GENERIC);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, BongoUpdateMessage message) {
        buffer.writeNbt(message.bongo.save(new CompoundTag(), buffer.registryAccess()));
        buffer.writeEnum(message.bongoMessageType);
    }

    private static BongoUpdateMessage decode(RegistryFriendlyByteBuf buffer) {
        Bongo bongo = new Bongo();
        bongo.load(Objects.requireNonNull(buffer.readNbt()), buffer.registryAccess());
        return new BongoUpdateMessage(bongo, buffer.readEnum(BongoMessageType.class));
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
            Bongo.updateClient(message.bongo, message.bongoMessageType);
        }
    }
}
