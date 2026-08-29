package io.github.noeppi_noeppi.mods.bongo.util;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

// When an ItemStack is loaded, it automatically fixes its nbt tag
// to for example contain a Damage key.
// This class provides ways to read the stack without this happening
public class StackTagReader {
    
    private static final Codec<ItemStack> LEGACY_STACK_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").forGetter(ItemStack::getItem),
            Codec.INT.optionalFieldOf("count", 1).forGetter(ItemStack::getCount)
    ).apply(instance, ItemStack::new));

    public static final Codec<ItemStack> DIRECT_STACK_CODEC = Codec.withAlternative(LEGACY_STACK_CODEC, ItemStack.CODEC);
    public static final Codec<ItemStack> SAFE_STACK_CODEC = Codec.withAlternative(LEGACY_STACK_CODEC, ItemStack.OPTIONAL_CODEC);
}
