package com.doteuu.maintenance.dev;

import static com.doteuu.testkit.Game.MC;

import com.doteuu.testkit.Game;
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
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.world.level.GameType;

/** The host opens a world for this computer only and writes the plan the way the server engine does; the guest lives through it. */
public final class ServerTest implements ClientModInitializer {
    private static final int PORT = 25597;
    private static final String SAFE = "안전한 곳에 머물러 주십시오";

    @Override
    public void onInitializeClient() {
        boolean guest = "guest".equals(System.getProperty("test.role"));
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Game.start(guest ? ServerTest::guest : ServerTest::host));
    }

    private static void plan(String windows, String names) throws Exception {
        Path file = Files.createDirectories(Path.of("dot")).resolve("maintenance.json");
        Path tmp = file.resolveSibling("maintenance.json.tmp");
        Files.writeString(tmp, "{\"schemaVersion\":1,\"windows\":[" + windows + "],\"allow\":{\"ops\":true,\"names\":[" + names + "]}}");
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String window(Instant start, Instant end) {
        return "{\"id\":\"test-1\",\"kind\":\"emergency\",\"startsAt\":\"" + start + "\",\"endsAt\":\"" + end + "\",\"message\":\"월드를 고치고 있습니다.\"}";
    }

    /** Whether the state file names this window as active or next; null for none. */
    private static boolean says(String key, String id) {
        try {
            JsonObject state = JsonParser.parseString(Files.readString(Path.of("dot/maintenance-state.json"))).getAsJsonObject();
            return id == null ? state.get(key).isJsonNull() : !state.get(key).isJsonNull() && id.equals(state.get(key).getAsString());
        } catch (Exception e) {
            return false;
        }
    }

    private static void command(Game game, String command) {
        game.run(() -> MC.player.connection.sendCommand(command));
    }

    private static void host(Game game) throws Exception {
        Files.deleteIfExists(Path.of("dot/maintenance.json"));
        Files.deleteIfExists(Path.of("config/dot-maintenance/commands.json"));
        game.newWorld(GameType.CREATIVE);
        game.open(PORT);
        game.check("nothing is added to a normal answer", false, Game.ping(PORT).contains("dotMaintenance"));
        game.signal("open");
        game.until("the guest", 100, () -> game.player("Guest") != null);
        game.pause(1500);

        Instant start = Instant.now().plusSeconds(33);
        plan(window(start, start.plusSeconds(600)), "");
        game.until("the plan to be read", 5, () -> says("next", "test-1"));
        JsonObject soon = JsonParser.parseString(Game.ping(PORT)).getAsJsonObject().getAsJsonObject("dotMaintenance");
        game.check("the server list knows what is coming", "upcoming emergency", soon.get("state").getAsString() + " " + soon.get("kind").getAsString());
        game.until("it to begin", 40, () -> says("active", "test-1"));
        game.check("it began on time", true, Math.abs(Instant.now().toEpochMilli() - start.toEpochMilli()) < 1000);
        game.pause(500);
        game.check("the guest was sent out, the owner was not", "1 true", MC.getSingleplayerServer().getPlayerCount() + " " + (game.player("Tester") != null));
        game.shot("host-during");
        game.signal("began");

        game.await("kept-out", 40);
        plan(window(start, start.plusSeconds(600)), "\"guest\"");
        game.pause(1500);
        game.signal("named");
        game.until("somebody on the list to come in", 40, () -> game.player("Guest") != null);
        game.pause(1500);
        game.check("who is on the list stays", true, game.player("Guest") != null);
        plan("", "");
        game.until("the end", 5, () -> says("active", null));
        game.check("the answer is a normal one again", false, Game.ping(PORT).contains("dotMaintenance"));

        // without the server engine
        command(game, "점검 예약 1 정전이 있습니다");
        game.pause(1500);
        game.signal("ordered");
        game.pause(2500);
        command(game, "점검 끝내기");
        game.pause(1500);
        game.signal("taken-back");
        game.pause(2000);
        command(game, "maintenance start");
        game.until("the guest to be sent out", 5, () -> game.player("Guest") == null);
        game.say("ok a command starts one at once");
        command(game, "점검 끝내기");
        game.until("its end", 5, () -> says("active", null));
        game.check("commands leave the plan alone", "{\"schemaVersion\":1,\"windows\":[],\"allow\":{\"ops\":true,\"names\":[]}}",
            Files.readString(Path.of("dot/maintenance.json")));
        game.pause(500);
        game.shot("host-chat");
        game.signal("done");
        game.await("guest-done", 40);
    }

    private static void guest(Game game) throws Exception {
        game.await("open", 100);
        game.check("the guest comes in", true, game.join(PORT));
        List<String> titles = new ArrayList<>();
        boolean early = false;
        boolean late = false;
        long end = System.currentTimeMillis() + 60_000;
        while (MC.player != null && System.currentTimeMillis() < end) {
            String title = game.title();
            if (!title.isEmpty() && (titles.isEmpty() || !titles.get(titles.size() - 1).equals(title))) {
                titles.add(title);
            }
            if (!early && title.startsWith("긴급 점검 30초 전")) {
                game.pause(700);
                game.shot("warning");
                early = true;
            }
            if (!late && title.startsWith("5 /")) {
                game.pause(200);
                game.shot("countdown");
                late = true;
            }
            game.pause(40);
        }
        List<String> expected = new ArrayList<>(List.of("긴급 점검 30초 전 / " + SAFE));
        for (int i = 10; i > 0; i--) {
            expected.add(i + " / 긴급 점검 · " + SAFE);
        }
        game.check("what is left is told at once", true, titles.get(0).matches("긴급 점검 3[123]초 전 / " + SAFE));
        game.check("every warning in the middle of the screen", expected, titles.subList(1, titles.size()));
        game.until("the last screen", 10, () -> !game.farewell().startsWith("no such"));
        String why = game.farewell();
        game.check("why: " + why.replace("\n", " | "), true,
            why.startsWith("지금은 긴급 점검 중입니다\n\n월드를 고치고 있습니다.\n\n") && why.endsWith("에 끝날 예정입니다. (약 10분 뒤)"));
        game.pause(300);
        game.shot("sent-out");

        game.await("began", 10);
        game.check("the door is closed", false, game.join(PORT));
        game.check("and says why", true, game.farewell().startsWith("지금은 긴급 점검 중입니다\n\n월드를 고치고 있습니다."));

        JsonObject answer = JsonParser.parseString(Game.ping(PORT)).getAsJsonObject();
        JsonObject m = answer.getAsJsonObject("dotMaintenance");
        game.check("the server list says it", "active emergency 월드를 고치고 있습니다.",
            m.get("state").getAsString() + " " + m.get("kind").getAsString() + " " + m.get("message").getAsString());
        game.check("with the server's clock", true, Math.abs(Instant.parse(m.get("now").getAsString()).toEpochMilli() - System.currentTimeMillis()) < 2000);
        game.check("and the rest is still there", true, answer.has("version") && answer.has("players"));
        game.run(() -> {
            ServerList list = new ServerList(MC);
            list.load();
            while (list.size() > 0) {
                list.remove(list.get(0));
            }
            list.add(new ServerData("우리 서버", "127.0.0.1:" + PORT, ServerData.Type.OTHER), false);
            list.save();
        });
        game.open(new JoinMultiplayerScreen(new TitleScreen()));
        game.pause(1500);
        game.shot("server-list");

        game.signal("kept-out");
        game.await("named", 20);
        game.check("somebody on the list comes in", true, game.join(PORT));
        game.await("ordered", 30);
        game.check("a command warns as well", true, game.title().startsWith("긴급 점검 1분 전"));
        game.pause(300);
        game.shot("ordered");
        game.await("taken-back", 20);
        game.check("and takes it back", "긴급 점검 취소 / 그대로 계속해도 됩니다", game.title());
        game.until("to be sent out", 20, () -> game.farewell().startsWith("지금은"));
        game.check("without an end", "지금은 긴급 점검 중입니다\n\n끝나는 시각은 아직 정해지지 않았습니다.", game.farewell());
        game.await("done", 20);
        game.check("and everybody may come back", true, game.join(PORT));
        game.pause(500);
        game.signal("guest-done");
    }
}
