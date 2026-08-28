package io.github.noeppi_noeppi.mods.bongo.compat.jei;

import io.github.noeppi_noeppi.mods.bongo.BongoMod;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class JeiIntegration {

    @Nullable
    private static Set<ItemStack> pendingStacks;
    @Nullable
    private static Set<ResourceLocation> pendingAdvancements;

    private JeiIntegration() {
    }

    public static void setBookmarks(Set<ItemStack> stacks, Set<ResourceLocation> advancements) {
        if (!ModList.get().isLoaded("jei")) return;

        pendingStacks = Set.copyOf(stacks);
        pendingAdvancements = Set.copyOf(advancements);
        applyPendingBookmarks();
    }

    public static void runtimeAvailable() {
        applyPendingBookmarks();
    }

    private static void applyPendingBookmarks() {
        if (pendingStacks == null || pendingAdvancements == null) return;

        try {
            IJeiRuntime runtime = BongoJeiPlugin.runtime;
            if (runtime == null) return;

            Object bookmarkList = getBookmarkList(runtime);
            clearBookmarks(bookmarkList);

            IIngredientManager ingredientManager = runtime.getIngredientManager();
            for (ItemStack stack : pendingStacks) {
                addBookmark(bookmarkList, ingredientManager, VanillaTypes.ITEM_STACK, stack);
            }

            if (ModList.get().isLoaded("jea")) {
                Object advancementType = Class.forName("de.melanx.jea.api.client.Jea").getField("ADVANCEMENT_TYPE").get(null);
                for (ResourceLocation advancement : pendingAdvancements) {
                    addBookmark(bookmarkList, ingredientManager, advancementType, getAdvancementIngredient(advancement));
                }
            }
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            BongoMod.logger.warn("JEI or JEA changed an integration class; Bongo bookmarks could not be updated.", e);
        } catch (Throwable throwable) {
            BongoMod.logger.warn("Could not modify JEI bookmark list.", throwable);
        }
    }

    private static Object getBookmarkList(IJeiRuntime runtime) throws ReflectiveOperationException {
        Object bookmarkOverlay = runtime.getBookmarkOverlay();
        Field bookmarkListField = findField(bookmarkOverlay.getClass(), "bookmarkList");
        return bookmarkListField.get(bookmarkOverlay);
    }

    private static void clearBookmarks(Object bookmarkList) throws ReflectiveOperationException {
        Class<?> bookmarkClass = Class.forName("mezz.jei.gui.bookmarks.IBookmark");
        Method remove = bookmarkList.getClass().getMethod("remove", bookmarkClass);
        Field listField = findField(bookmarkList.getClass(), "bookmarksList", "list");
        List<?> bookmarks = new ArrayList<>((List<?>) listField.get(bookmarkList));
        for (Object bookmark : bookmarks) {
            remove.invoke(bookmarkList, bookmark);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void addBookmark(Object bookmarkList, IIngredientManager ingredientManager, Object ingredientType, @Nullable Object ingredient) throws ReflectiveOperationException {
        if (ingredient == null) return;

        Optional<?> typed = ingredientManager.createTypedIngredient((IIngredientType) ingredientType, ingredient, false);
        if (typed.isEmpty()) {
            BongoMod.logger.warn("Failed to create JEI ingredient for Bongo bookmark: {}", ingredient);
            return;
        }

        Field bookmarkFactoryField = findField(bookmarkList.getClass(), "bookmarkFactory");
        Object bookmarkFactory = bookmarkFactoryField.get(bookmarkList);
        Method create = bookmarkFactory.getClass().getMethod("create", ITypedIngredient.class);
        Object ingredientBookmark = create.invoke(bookmarkFactory, typed.get());

        Class<?> bookmarkClass = Class.forName("mezz.jei.gui.bookmarks.IBookmark");
        Method add = bookmarkList.getClass().getMethod("add", bookmarkClass);
        add.invoke(bookmarkList, ingredientBookmark);
    }

    private static Field findField(Class<?> type, String... names) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (String name : names) {
                try {
                    Field field = current.getDeclaredField(name);
                    field.setAccessible(true);
                    return field;
                } catch (NoSuchFieldException ignored) {
                }
            }
        }
        throw new NoSuchFieldException(String.join(" or ", names) + " in " + type.getName());
    }

    @Nullable
    private static Object getAdvancementIngredient(ResourceLocation id) throws ReflectiveOperationException {
        Class<?> jeaClass = Class.forName("de.melanx.jea.api.client.Jea");
        Method getAdvancement = jeaClass.getMethod("getAdvancement", ResourceLocation.class);
        return getAdvancement.invoke(null, id);
    }
}
