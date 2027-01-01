package com.doteuu.dottranslate.dev;

import static com.doteuu.testkit.Game.MC;

import com.doteuu.dottranslate.DotTranslate;
import com.doteuu.testkit.Game;
import com.google.gson.JsonParseException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.locks.LockSupport;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;

/**
 * Looks through a whole modpack for names, signs and books that are still not translated: gradlew runPack -Ppack=(a game folder).
 * What is left is in test/left.txt. With test/steps.txt it also plays: a line is a command, or one of
 * {@code talk} (to the nearest creature), {@code names}, {@code held}, {@code book} (the one in the hand), {@code wait (ms)}, {@code shot (name)}.
 */
final class PackTest {
    private static final Pattern WORD = Pattern.compile("\\p{IsLatin}{3}");
    private final Map<String, String> pages = new TreeMap<>();
    private final Map<String, String> signs = new TreeMap<>();
    private final Map<String, String> names = new TreeMap<>();
    private HolderLookup.Provider registries;

    static void play(Game game) throws Exception {
        // some packs load their resources twice, and a world made in between never opens
        long[] busy = {System.currentTimeMillis()};
        game.until("the pack to settle", 120, () -> {
            if (MC.getOverlay() != null) busy[0] = System.currentTimeMillis();
            return System.currentTimeMillis() - busy[0] > 8000;
        });
        // and some greet the player with a screen of their own
        Thread.ofPlatform().daemon().start(() -> {
            while (MC.player == null || MC.getOverlay() != null) LockSupport.parkNanos(200_000_000);
            LockSupport.parkNanos(1_500_000_000);
            game.run(() -> MC.setScreen(null));
        });
        game.newWorld(GameType.CREATIVE);
        new PackTest().look(game);
        Path steps = Path.of("test", "steps.txt");
        if (Files.exists(steps)) for (String step : Files.readAllLines(steps)) if (!step.isBlank()) step(game, step.strip());
    }

    private void look(Game game) throws Exception {
        int files = game.server(() -> {
            MinecraftServer server = MC.getSingleplayerServer();
            registries = server.registryAccess();
            var found = server.getResourceManager().listResources("structure", at -> at.getPath().endsWith(".nbt"));
            for (var file : found.entrySet()) {
                try (InputStream in = file.getValue().open()) {
                    CompoundTag tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
                    read(DataFixTypes.STRUCTURE.updateToCurrentVersion(server.getFixerUpper(), tag, NbtUtils.getDataVersion(tag, 500)), file.getKey().toString());
                } catch (Exception broken) {
                    game.say("ok (not read: " + file.getKey() + ")");
                }
            }
            return found.size();
        });
        List<String> left = new ArrayList<>();
        int shown = 0;
        for (var kind : List.of(Map.entry("page", pages), Map.entry("sign", signs), Map.entry("name", names))) {
            for (var text : kind.getValue().entrySet()) {
                String seen = game.client(() -> shown(kind.getKey(), text.getKey()));
                if (seen.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HANGUL)) shown++;
                else if (WORD.matcher(seen).find()) left.add(kind.getKey() + "\t" + text.getValue() + "\t" + seen.replace("\n", "\\n"));
            }
        }
        Files.write(Path.of("test", "left.txt"), left);
        game.say("ok " + files + " structures: " + pages.size() + " pages, " + signs.size() + " sign lines, " + names.size() + " names; " + shown + " in Korean, " + left.size() + " without");
    }

    private String shown(String kind, String json) {
        Component text = Component.Serializer.fromJson(json, registries);
        return switch (kind) {
            case "page" -> new BookViewScreen.BookAccess(List.of(text)).getPage(0).getString();
            case "sign" -> DotTranslate.sign(text).getString();
            default -> text.getString();
        };
    }

    private void read(CompoundTag tag, String from) {
        for (String key : tag.getAllKeys()) {
            Tag value = tag.get(key);
            if (key.equals("minecraft:written_book_content")) {
                WrittenBookContent.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), value).ifSuccess(book -> {
                    book.getPages(false).forEach(page -> pages.putIfAbsent(Component.Serializer.toJson(page, registries), from));
                    names.putIfAbsent(Component.Serializer.toJson(Component.literal(book.title().raw()), registries), from);
                    names.putIfAbsent(Component.Serializer.toJson(Component.literal(book.author()), registries), from);
                });
            } else if (value instanceof CompoundTag inside) {
                read(inside, from);
            } else if (value instanceof ListTag list) {
                for (Tag part : list) {
                    if (part instanceof CompoundTag inside) read(inside, from);
                    else if (key.equals("messages") || key.equals("minecraft:lore")) text(signs, part.getAsString(), from);
                }
            } else if (key.equals("CustomName") || key.equals("minecraft:custom_name") || key.equals("minecraft:item_name")) {
                text(names, value.getAsString(), from);
            }
        }
    }

    private void text(Map<String, String> to, String json, String from) {
        try {
            if (Component.Serializer.fromJson(json, registries) != null) to.putIfAbsent(json, from);
        } catch (JsonParseException notText) {
            // nothing a player could read
        }
    }

    private static void step(Game game, String step) throws Exception {
        String[] words = step.split(" ", 2);
        switch (words[0]) {
            case "wait" -> game.pause(Integer.parseInt(words[1]));
            case "shot" -> game.shot(words[1]);
            case "names" -> game.say("ok around: " + game.client(() -> near().stream().map(e -> e.getType().getDescription().getString() + " = " + e.getName().getString()).toList()));
            case "held" -> game.say("ok in the hand: " + game.client(() -> MC.player.getMainHandItem().getHoverName().getString()));
            case "key" -> game.say("ok " + words[1] + " = " + game.client(() -> net.minecraft.network.chat.Component.translatable(words[1]).getString()));
            case "talk" -> game.run(() -> MC.gameMode.interact(MC.player, near().getFirst(), InteractionHand.MAIN_HAND));
            case "book" -> {
                var book = game.client(() -> BookViewScreen.BookAccess.fromItem(MC.player.getMainHandItem()));
                for (int i = 0; i < game.client(book::getPageCount); i++) {
                    int page = i;
                    game.open(new BookViewScreen(book));
                    game.run(() -> ((BookViewScreen) MC.screen).setPage(page));
                    game.pause(150);
                    game.shot("book-" + i);
                }
                game.run(() -> MC.setScreen(null));
            }
            default -> game.server(() -> {
                ServerPlayer player = game.player("Tester");
                player.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), step);
                return null;
            });
        }
    }

    private static List<Entity> near() {
        List<Entity> near = new ArrayList<>();
        MC.level.entitiesForRendering().forEach(e -> {
            if (!(e instanceof Player) && e.distanceTo(MC.player) < 24) near.add(e);
        });
        near.sort((a, b) -> Float.compare(a.distanceTo(MC.player), b.distanceTo(MC.player)));
        return near;
    }
}
