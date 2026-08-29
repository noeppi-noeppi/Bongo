package io.github.noeppi_noeppi.mods.bongo.util;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class PotionTextureRenderCache {

    private static final Map<ResourceLocation, ResourceLocation> CACHE = new HashMap<>();

    public static ResourceLocation getRenderTexture(MobEffect effect) {
        ResourceLocation id = Objects.requireNonNull(BuiltInRegistries.MOB_EFFECT.getKey(effect));
        if (CACHE.containsKey(id)) {
            return CACHE.get(id);
        } else {
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "textures/mob_effect/" + id.getPath() + ".png");
            CACHE.put(id, texture);
            return texture;
        }
    }
}
