package com.doteuu.dotchat.dev;

/** Which part to play: {@code gradlew :dot-chat:fabric:runChatTest -Prole=...} */
final class TestRun {
    private TestRun() {
    }

    static void start() {
        String role = System.getProperty("dotchat.role", "test");
        Game.start("chat-test", switch (role) {
            case "keyboard" -> KeyboardTest::play;
            case "host" -> NetworkTest::host;
            case "guest" -> NetworkTest::guest;
            default -> ChatTest::play;
        });
    }
}
