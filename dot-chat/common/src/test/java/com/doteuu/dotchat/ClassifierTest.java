package com.doteuu.dotchat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.doteuu.dotchat.logic.Classifier;
import com.doteuu.dotchat.logic.Classifier.Message;
import com.doteuu.dotchat.logic.Classifier.Player;
import com.doteuu.dotchat.logic.Classifier.Result;
import com.doteuu.dotchat.logic.Fingerprint;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.net.Payload.Hint;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ClassifierTest {
    private static final UUID STEVE = new UUID(0, 1);
    private static final UUID STEVE2 = new UUID(0, 2);
    private static final UUID ALEX = new UUID(0, 3);
    private static final List<Player> PLAYERS = List.of(
        new Player(STEVE, "Steve", null), new Player(STEVE2, "Steve2", null), new Player(ALEX, "Alex", "알렉스"));

    private static Result plain(String text) {
        return Classifier.classify(new Message(text, null, null, null, null), null, PLAYERS);
    }

    @ParameterizedTest
    @CsvSource({
        "minecraft:chat, PUBLIC",
        "minecraft:emote_command, PUBLIC",
        "minecraft:team_msg_command_incoming, PUBLIC",
        "minecraft:msg_command_incoming, WHISPER",
        "minecraft:msg_command_outgoing, WHISPER",
        "minecraft:say_command, NOTICE",
        "paper:raw, PUBLIC",
        "somechat:private_message, WHISPER",
    })
    void trustsTheChatType(String type, Kind expected) {
        Result r = Classifier.classify(new Message("Steve hi", type, null, STEVE, "Steve"), null, PLAYERS);
        assertEquals(new Result(expected, STEVE), r);
    }

    @Test
    void findsTheSenderByNameWhenNobodySigned() {
        Message m = new Message("[VIP] 알렉스: hi", "minecraft:chat", null, null, "[VIP] 알렉스");
        assertEquals(new Result(Kind.PUBLIC, ALEX), Classifier.classify(m, null, PLAYERS));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "<Steve> hi", "[Admin] Steve: hi", "Steve » hi", "§7[Lv.3]§r Steve : Alex: hello", "[월드] [VIP] Steve > 안녕",
        "Steve님: 안녕하세요", "★ Steve ▶ 안녕"
    })
    void recognisesChatSentAsSystemMessage(String text) {
        assertEquals(new Result(Kind.PUBLIC, STEVE), plain(text));
    }

    @Test
    void tellsSimilarNamesApart() {
        assertEquals(STEVE2, plain("<Steve2> hi").sender());
        assertEquals(ALEX, plain("알렉스: hi").sender());
    }

    /** Names with colours, or with a space at the end, are longer than what is left of them in the line. */
    @Test
    void namesAreLookedForAsTheyAreShown() {
        for (String shown : List.of("Steve ", "§a[VIP] §fSteve", "§l§6Steve§r ")) {
            List<Player> players = List.of(new Player(STEVE, "steve_real", shown), new Player(ALEX, "Alex", null));
            for (String line : List.of(shown + ": hi", "<" + shown.trim() + "> hi")) {
                assertEquals(STEVE, Classifier.classify(new Message(line, null, null, null, null), null, players).sender(), line);
            }
            assertNull(Classifier.classify(new Message(shown, null, null, null, null), null, players).sender(), "nothing said");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[Steve -> me] hi", "[me -> Steve] hi", "[VIP Steve → 나] 안녕", "From Steve: hi", "To Steve: hi",
        "Steve whispers to you: hi", "You whisper to Steve: hi", "[귓속말] Steve: 안녕", "Steve님의 귓속말: 안녕"
    })
    void recognisesWhispersSentAsSystemMessage(String text) {
        assertEquals(new Result(Kind.WHISPER, STEVE), plain(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Steve joined the game", "서버가 5분 뒤 다시 시작됩니다", "[공지] 오늘 저녁 점검", "Welcome, Steve! Type /help",
        "Steve", "Nobody: hi", "You have 3 new mails: read them"
    })
    void leavesTheRestAsNotice(String text) {
        Result r = plain(text);
        assertEquals(Kind.NOTICE, r.kind());
        assertNull(r.sender());
    }

    @Test
    void usesTranslationKeys() {
        assertEquals(Kind.WHISPER,
            Classifier.classify(new Message("x", null, "commands.message.display.incoming", null, null), null, PLAYERS).kind());
        assertEquals(Kind.NOTICE,
            Classifier.classify(new Message("Steve was slain: Alex", null, "death.attack.player", null, null), null, PLAYERS).kind());
        assertEquals(Kind.PUBLIC,
            Classifier.classify(new Message("<X> hi", null, "chat.type.text", null, null), null, PLAYERS).kind());
    }

    @Test
    void theServerKnowsBetterThanGuessing() {
        Hint notice = new Hint(Kind.NOTICE, STEVE, Fingerprint.of("hi"));
        assertEquals(new Result(Kind.NOTICE, STEVE),
            Classifier.classify(new Message("[Broadcast] Steve: hi", null, null, null, null), notice, PLAYERS));
        Hint whisper = new Hint(Kind.WHISPER, ALEX, Fingerprint.of("hi"));
        // but a signed message says itself what it is
        assertEquals(new Result(Kind.PUBLIC, STEVE),
            Classifier.classify(new Message("<Steve> hi", "minecraft:chat", null, STEVE, "Steve"), whisper, PLAYERS));
    }
}
