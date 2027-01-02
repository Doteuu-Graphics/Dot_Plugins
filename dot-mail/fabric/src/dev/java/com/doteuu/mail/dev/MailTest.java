package com.doteuu.mail.dev;

import static com.doteuu.testkit.Game.MC;

import com.doteuu.mail.api.MailApi;
import com.doteuu.testkit.Game;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;

/** The host writes letters the way the server engine does; the guest reads and takes them with an ordinary game. */
public final class MailTest implements ClientModInitializer {
    private static final int PORT = 25598;
    private static final List<String> CHAT = new ArrayList<>();

    @Override
    public void onInitializeClient() {
        boolean guest = "guest".equals(System.getProperty("test.role"));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> CHAT.add(message.getString()));
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Game.start(guest ? MailTest::guest : MailTest::host));
    }

    // ---- the server's side ----

    private static void put(String name, String json) throws Exception {
        Path file = Files.createDirectories(Path.of("dot/mail/outbox")).resolve(name + ".json");
        Path tmp = file.resolveSibling(name + ".json.tmp");
        Files.writeString(tmp, json);
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static void send(String id, String title, String to, String items) throws Exception {
        put(id, "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"action\":\"send\",\"from\":\"운영팀\",\"title\":\"" + title + "\","
            + "\"body\":\"모두 새해 복 많이 받으세요!\\n올해도 함께 즐겁게 놉니다. 작은 선물을 넣었으니 가방을 비우고 받아 주십시오. 궁금한 것은 언제든 물어보십시오.\",\"to\":" + to
            + ",\"items\":[" + items + "],\"sentAt\":\"" + Instant.now() + "\",\"expiresAt\":\"" + Instant.now().plusSeconds(86400) + "\"}");
    }

    private static final String ALL = "{\"all\":true,\"names\":[]}";

    private static String item(String id, int count) {
        return "{\"id\":\"" + id + "\",\"count\":" + count + "}";
    }

    private static boolean sent() {
        try (var files = Files.list(Path.of("dot/mail/outbox"))) {
            return files.findAny().isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private static JsonObject state(String id) {
        try {
            for (JsonElement e : json("dot/mail/state.json").getAsJsonArray("mails")) {
                if (e.getAsJsonObject().get("id").getAsString().equals(id)) {
                    return e.getAsJsonObject();
                }
            }
        } catch (Exception e) {
            // being written, or not there yet
        }
        return new JsonObject();
    }

    private static JsonObject json(String file) throws Exception {
        return JsonParser.parseString(Files.readString(Path.of(file))).getAsJsonObject();
    }

    private static int has(Game game, net.minecraft.world.item.Item item) {
        return game.server(() -> game.player("Guest").getInventory().countItem(item));
    }

    private static MailApi.Claim take(Game game, String id) {
        return game.server(() -> MailApi.get().claim(game.player("Guest"), id));
    }

    private static MailApi.Letter letter(Game game, String id) {
        return game.server(() -> MailApi.get().letters(game.player("Guest")).stream().filter(l -> l.id().equals(id)).findAny().orElse(null));
    }

    private static void host(Game game) throws Exception {
        game.newWorld(GameType.SURVIVAL);
        List<String> arrived = new ArrayList<>();
        game.server(() -> {
            MailApi.get().onArrival((p, l) -> arrived.add(p.getGameProfile().getName() + " " + l.id()));
            return null;
        });
        send("early", "먼저 온 편지", "{\"all\":false,\"names\":[\"guest\"]}", "");
        send("gift", "새해 선물", ALL, item("minecraft:diamond", 16) + "," + item("minecraft:ender_pearl", 20));
        send("wrong", "잘못된 편지", ALL, item("nothing:here", 1));
        game.until("the outbox to be emptied", 5, MailTest::sent);
        game.pause(500);
        game.check("the owner is told", true, CHAT.stream().anyMatch(s -> s.startsWith("[메일] 새 메일이 왔습니다: 새해 선물 (아이템이 들어 있습니다)")));
        game.check("only who got it", List.of("Tester gift"), arrived);
        game.until("the state", 8, () -> state("gift").has("read"));
        JsonObject failed = json("dot/mail/state.json").getAsJsonArray("failed").get(0).getAsJsonObject();
        game.check("what could not be sent is explained", "wrong unknown item: nothing:here", failed.get("id").getAsString() + " " + failed.get("reason").getAsString());
        game.open(PORT);
        game.signal("open");

        // the guest was not there when these were sent
        game.until("the guest", 100, () -> game.player("Guest") != null);
        game.await("guest-took", 60);
        game.check("the guest has the gift once", "16 20", has(game, Items.DIAMOND) + " " + has(game, Items.ENDER_PEARL));
        game.check("a second time gives nothing", new MailApi.Claim(0, 0, "받을 아이템이 없습니다."), take(game, "gift"));
        game.until("the numbers", 8, () -> state("gift").get("claimed").getAsInt() == 1 && state("early").get("read").getAsInt() == 1);

        // the disk right after taking, as a sudden end would leave it
        ServerPlayer guest = game.player("Guest");
        Path file = MC.getSingleplayerServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(guest.getUUID() + ".dat");
        send("crash", "꺼져도 그대로", "{\"all\":false,\"names\":[\"Guest\"]}", item("minecraft:emerald", 7));
        game.until("the outbox to be emptied", 5, MailTest::sent);
        game.server(() -> {
            MC.getSingleplayerServer().saveEverything(true, true, true);
            return null;
        });
        Path before = Path.of("before.dat");
        Files.copy(file, before, StandardCopyOption.REPLACE_EXISTING);
        game.check("seven given", new MailApi.Claim(7, 0, null), take(game, "crash"));
        CompoundTag saved = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        game.check("item and record are on the disk together", "true true",
            saved.getList("Inventory", 10).toString().contains("emerald") + " " + saved.getCompound("fabric:attachments").toString().contains("crash"));
        CompoundTag old = NbtIo.readCompressed(before, NbtAccounter.unlimitedHeap());
        game.check("and neither was before", "false false",
            old.getList("Inventory", 10).toString().contains("emerald") + " " + old.getCompound("fabric:attachments").toString().contains("crash"));

        // the player's file goes back to before taking, as after a crash or a restored backup
        game.signal("leave");
        game.until("the guest to leave", 20, () -> game.player("Guest") == null);
        game.pause(500);
        Files.copy(before, file, StandardCopyOption.REPLACE_EXISTING);
        game.signal("rolled-back");
        game.until("the guest again", 40, () -> game.player("Guest") != null);
        game.pause(500);
        game.check("not in the bag, so still in the letter", "0 7", has(game, Items.EMERALD) + " " + letter(game, "crash").items().get(0).left());
        game.until("the numbers to follow", 8, () -> state("crash").has("claimed") && state("crash").get("claimed").getAsInt() == 0);
        take(game, "crash");
        game.check("taken again, seven in all", 7, has(game, Items.EMERALD));

        // a full bag
        game.server(() -> {
            var bag = game.player("Guest").getInventory();
            bag.clearContent();
            for (int i = 0; i < 36; i++) {
                bag.setItem(i, new ItemStack(Items.DIRT, 64));
            }
            bag.setItem(3, new ItemStack(Items.DIAMOND, 60));
            bag.setItem(4, ItemStack.EMPTY);
            return null;
        });
        send("many", "많은 선물", ALL, item("minecraft:diamond", 200) + "," + item("minecraft:diamond_sword", 2));
        game.until("the outbox to be emptied", 5, MailTest::sent);
        game.check("what fits is given, the rest stays", new MailApi.Claim(68, 134, "가방이 꽉 찼습니다. 남은 아이템은 메일에 그대로 있습니다."), take(game, "many"));
        game.check("sixty-eight more", 128, has(game, Items.DIAMOND));
        game.check("nothing more goes in", 0, take(game, "many").given());
        game.server(() -> {
            game.player("Guest").setGameMode(GameType.CREATIVE);
            return null;
        });
        game.check("not in creative mode either", 134, take(game, "many").left());
        game.server(() -> {
            game.player("Guest").setGameMode(GameType.SURVIVAL);
            game.player("Guest").getInventory().setItem(5, ItemStack.EMPTY);
            return null;
        });
        game.signal("half");
        game.await("half-seen", 30);
        game.server(() -> {
            game.player("Guest").getInventory().clearContent();
            return null;
        });
        int left = letter(game, "many").items().get(0).left();
        game.check("the rest later", new MailApi.Claim(left + 2, 0, null), take(game, "many"));
        game.check("in heaps of an ordinary size", true, game.server(() -> game.player("Guest").getInventory().items.stream().allMatch(s -> s.getCount() <= s.getMaxStackSize())));
        game.check("two swords apart", 2L, game.server(() -> game.player("Guest").getInventory().items.stream().filter(s -> s.is(Items.DIAMOND_SWORD)).count()));
        game.check("nothing on the ground", 0, game.server(() -> MC.getSingleplayerServer().overworld().getEntitiesOfClass(
            net.minecraft.world.entity.item.ItemEntity.class, game.player("Guest").getBoundingBox().inflate(20)).size()));

        // dying
        send("grave", "쓰러졌을 때", ALL, item("minecraft:apple", 1));
        game.until("the outbox to be emptied", 5, MailTest::sent);
        game.server(() -> {
            game.player("Guest").kill();
            return null;
        });
        game.check("not while lying dead", 0, take(game, "grave").given());
        game.signal("died");
        game.await("alive", 30);
        game.check("and what was taken stays taken", 0, take(game, "gift").given());

        // taking back
        put("grave.cancel", "{\"schemaVersion\":1,\"id\":\"grave\",\"action\":\"cancel\"}");
        game.until("the outbox to be emptied", 5, MailTest::sent);
        game.check("a letter taken back is gone", true, letter(game, "grave") == null);

        // from inside the game
        game.run(() -> MC.player.connection.sendCommand("op Tester"));
        game.server(() -> {
            MC.getSingleplayerServer().getCommands().performPrefixedCommand(MC.getSingleplayerServer().createCommandSourceStack(),
                "메일 보내기 Guest \"직접 쓴 편지\" \"안녕하세요\" minecraft:golden_apple 3");
            return null;
        });
        game.pause(500);
        game.check("an operator can write too", "서버 golden_apple 3", game.server(() -> {
            MailApi.Letter l = MailApi.get().letters(game.player("Guest")).get(0);
            return l.from() + " " + l.items().get(0).id().replace("minecraft:", "") + " " + l.items().get(0).left();
        }));
        game.signal("written");

        // what can be sent
        game.until("the list of items", 60, () -> Files.exists(Path.of("dot/items.json")) && korean("minecraft:diamond").startsWith("다이아몬드"));
        game.check("names in both languages", "다이아몬드 Diamond Minecraft 64", korean("minecraft:diamond"));
        game.check("no air", "", korean("minecraft:air"));
        game.say("ok " + json("dot/items.json").getAsJsonArray("items").size() + " items");
        game.await("guest-done", 60);
    }

    private static String korean(String id) {
        try {
            for (JsonElement e : json("dot/items.json").getAsJsonArray("items")) {
                JsonObject i = e.getAsJsonObject();
                if (i.get("id").getAsString().equals(id)) {
                    return i.get("name").getAsString() + " " + i.get("nameEn").getAsString() + " " + i.get("source").getAsString() + " " + i.get("maxCount");
                }
            }
        } catch (Exception e) {
            // being written
        }
        return "";
    }

    // ---- the player's side ----

    private static ItemStack slot(Game game, int slot) {
        return game.client(() -> MC.player.containerMenu.getSlot(slot).getItem().copy());
    }

    private static String name(Game game, int slot) {
        return slot(game, slot).getHoverName().getString();
    }

    private static void click(Game game, int slot, int button, ClickType type) throws Exception {
        game.run(() -> MC.gameMode.handleInventoryMouseClick(MC.player.containerMenu.containerId, slot, button, type, MC.player));
        game.pause(500);
    }

    private static void command(Game game, String command) throws Exception {
        game.run(() -> MC.player.connection.sendCommand(command));
        game.pause(700);
    }

    /** Everything the player's own game believes to hold, the hand and the mouse included. */
    private static int holds(Game game, net.minecraft.world.item.Item item) {
        return game.client(() -> {
            ItemStack mouse = MC.player.containerMenu.getCarried();
            return MC.player.getInventory().countItem(item) + (mouse.is(item) ? mouse.getCount() : 0);
        });
    }

    private static void guest(Game game) throws Exception {
        game.await("open", 100);
        game.check("the guest comes in", true, game.join(PORT));
        game.until("the greeting", 10, () -> CHAT.stream().anyMatch(s -> s.startsWith("[메일] 안 읽은 메일이 2통 있습니다.")));
        game.say("ok told about letters from before");
        command(game, "메일");
        game.until("the mailbox", 5, () -> MC.screen instanceof ContainerScreen);
        game.check("newest first", "새해 선물, 먼저 온 편지, 모두 받기", name(game, 0) + ", " + name(game, 1) + ", " + name(game, 49));
        game.pause(300);
        game.shot("list");
        for (ClickType type : new ClickType[] {ClickType.SWAP, ClickType.THROW, ClickType.CLONE, ClickType.PICKUP_ALL}) {
            click(game, 49, type == ClickType.SWAP ? 40 : 0, type);
        }
        click(game, 49, 0, ClickType.SWAP);
        game.check("the pictures cannot be taken", 0, holds(game, Items.HOPPER) + holds(game, Items.CHEST));
        click(game, 1, 0, ClickType.PICKUP);
        game.check("a letter opens", "먼저 온 편지", name(game, 4));
        click(game, 45, 0, ClickType.PICKUP);
        click(game, 0, 0, ClickType.PICKUP);
        game.check("with its items", "새해 선물 16 20 받기", name(game, 4) + " " + slot(game, 18).getCount() + " " + slot(game, 19).getCount() + " " + name(game, 49));
        game.shot("letter");
        click(game, 18, 0, ClickType.QUICK_MOVE);
        game.check("an item's picture is not the item", 0, holds(game, Items.DIAMOND));
        game.run(() -> {
            for (int i = 0; i < 5; i++) { // as fast as a mouse can
                MC.gameMode.handleInventoryMouseClick(MC.player.containerMenu.containerId, 49, 0, ClickType.PICKUP, MC.player);
            }
        });
        game.pause(700);
        game.check("taken once, however often it is clicked", "16 20", holds(game, Items.DIAMOND) + " " + holds(game, Items.ENDER_PEARL));
        game.shot("taken");
        click(game, 4, 0, ClickType.PICKUP);
        game.check("the whole text in the chat", true, CHAT.get(CHAT.size() - 1).contains("모두 새해 복 많이 받으세요!\n"));
        game.run(() -> MC.player.closeContainer());
        game.signal("guest-took");

        game.await("leave", 60);
        game.run(() -> { // in one go, the way the pause screen does it
            MC.level.disconnect();
            MC.disconnect();
            MC.setScreen(new TitleScreen());
        });
        game.await("rolled-back", 30);
        game.check("back again", true, game.join(PORT));

        game.await("half", 40);
        game.check("told while playing", true, CHAT.stream().anyMatch(s -> s.startsWith("[메일] 새 메일이 왔습니다: 많은 선물")));
        game.shot("arrived");
        command(game, "메일 열기 many");
        game.check("what is left is shown", true, slot(game, 18).getCount() == 99 && slot(game, 19).getCount() == 2);
        game.pause(200);
        game.shot("half");
        command(game, "메일 받기");
        game.run(() -> MC.player.closeContainer());
        game.pause(200);
        game.shot("half-chat");
        game.signal("half-seen");

        game.await("died", 40);
        game.pause(500);
        game.run(() -> MC.player.respawn());
        game.until("to live again", 10, () -> MC.player != null && MC.player.isAlive());
        game.pause(1000);
        game.run(() -> MC.setScreen(null));
        game.signal("alive");
        game.await("written", 40);
        command(game, "mail send Tester \"x\" \"y\"");
        game.check("not everybody can write", false, CHAT.stream().anyMatch(s -> s.contains("메일을 보냈습니다")));
        command(game, "mail");
        game.check("the letter from inside the game", "직접 쓴 편지", name(game, 0));
        game.shot("end");
        game.signal("guest-done");
    }
}
