package com.doteuu.mail.fabric;

import com.doteuu.mail.logic.Catalogue;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Writes down every item of this server with its names, for the program that sends the letters. */
final class ItemList {
    private record Found(ResourceLocation id, Component name, int most) {
    }

    private ItemList() {
    }

    static void write(MinecraftServer server, Path folder) {
        List<Found> found = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && item.isEnabled(server.getWorldData().enabledFeatures())) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                ItemStack stack = new ItemStack(item);
                Component name;
                try {
                    name = item.getName(stack);
                } catch (RuntimeException | LinkageError e) { // a mod that only thought of players' games
                    name = Component.translatable(item.getDescriptionId());
                }
                found.add(new Found(id, name, stack.getMaxStackSize()));
            }
        }
        // reading every mod's texts takes a moment, and the game's own may have to be fetched
        Thread thread = new Thread(() -> {
            Words english = Words.installed("en_us");
            Words korean = Words.installed("ko_kr");
            try {
                korean.addMojangs("ko_kr");
            } catch (Exception e) {
                DotMail.LOG.warn("no Korean names for the game's own items this time: {}", e.toString());
            }
            Map<String, String> sources = sources();
            List<Catalogue.Entry> entries = new ArrayList<>();
            for (Found f : found) {
                String en = english.name(f.name);
                String ko = korean.name(f.name);
                String plain = en != null ? en : ko != null ? ko : f.id.toString();
                entries.add(new Catalogue.Entry(f.id.toString(), ko != null ? ko : plain, plain,
                    sources.getOrDefault(f.id.getNamespace(), f.id.getNamespace()), f.most));
            }
            try {
                boolean changed = Catalogue.write(folder, SharedConstants.getCurrentVersion().getName(), entries, Instant.now());
                DotMail.LOG.info("{} items can be sent{}", entries.size(), changed ? "" : ", the same as before");
            } catch (IOException e) {
                DotMail.LOG.warn("could not write the list of items", e);
            }
        }, "dot-mail items");
        thread.setDaemon(true);
        thread.start();
    }

    /** For a namespace the name of the mod it belongs to. */
    private static Map<String, String> sources() {
        Map<String, String> names = new HashMap<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            names.put(mod.getMetadata().getId(), mod.getMetadata().getName());
        }
        // some mods use another namespace than their own id
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            for (Path root : mod.getRootPaths()) {
                try (DirectoryStream<Path> spaces = Files.newDirectoryStream(root.resolve("assets"))) {
                    spaces.forEach(s -> names.putIfAbsent(s.getFileName().toString().replace("/", ""), mod.getMetadata().getName()));
                } catch (IOException | RuntimeException e) {
                    // no such folder in this one
                }
            }
        }
        return names;
    }
}
