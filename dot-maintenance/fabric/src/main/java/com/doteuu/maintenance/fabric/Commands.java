package com.doteuu.maintenance.fabric;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.doteuu.maintenance.logic.Event;
import com.doteuu.maintenance.logic.Maintenance;
import com.doteuu.maintenance.logic.Window;
import com.mojang.brigadier.CommandDispatcher;
import java.time.Duration;
import java.time.Instant;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

/** {@code /점검}: anybody may ask, operators may start and end one without the server engine. */
final class Commands {
    private static final int OPERATOR = 3;
    private static final int MAX_MINUTES = 7 * 24 * 60;

    private Commands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        add(dispatcher, "점검", "시작", "예약", "끝내기");
        add(dispatcher, "maintenance", "start", "in", "end");
    }

    private static void add(CommandDispatcher<CommandSourceStack> dispatcher, String root, String start, String in, String end) {
        dispatcher.register(literal(root)
            .executes(c -> status(c.getSource()))
            .then(literal(start).requires(s -> s.hasPermission(OPERATOR))
                .executes(c -> order(c.getSource(), 0, ""))
                .then(argument("이유", greedyString()).executes(c -> order(c.getSource(), 0, getString(c, "이유")))))
            .then(literal(in).requires(s -> s.hasPermission(OPERATOR))
                .then(argument("분", integer(1, MAX_MINUTES))
                    .executes(c -> order(c.getSource(), getInteger(c, "분"), ""))
                    .then(argument("이유", greedyString()).executes(c -> order(c.getSource(), getInteger(c, "분"), getString(c, "이유"))))))
            .then(literal(end).requires(s -> s.hasPermission(OPERATOR)).executes(c -> end(c.getSource()))));
    }

    private static int status(CommandSourceStack source) {
        Maintenance m = DotMaintenance.current();
        Instant now = Instant.now();
        Window active = m.active();
        Window next = m.next();
        Component answer = active != null ? DotMaintenance.line(active, "지금은 점검 중입니다. " + DotMaintenance.TEXTS.end(active, now))
            : next != null ? DotMaintenance.line(next, DotMaintenance.TEXTS.chat(
                new Event.Warning(next, (int) Math.min(Integer.MAX_VALUE, Duration.between(now, next.start()).toSeconds() + 1)), now, m.safePlace()))
            : Component.literal("예정된 점검이 없습니다.");
        source.sendSuccess(() -> answer, false);
        return 1;
    }

    private static int order(CommandSourceStack source, int minutes, String reason) {
        Maintenance m = DotMaintenance.current();
        if (m.active() != null) {
            source.sendFailure(Component.literal("이미 점검 중입니다."));
            return 0;
        }
        Instant now = Instant.now();
        m.order(now, now.plusSeconds(minutes * 60L), reason);
        source.sendSuccess(() -> Component.literal(minutes == 0 ? "점검을 시작했습니다. 끝낼 때는 /점검 끝내기를 써 주십시오."
            : minutes + "분 뒤에 점검을 시작합니다. 취소하거나 끝낼 때는 /점검 끝내기를 써 주십시오."), true);
        return 1;
    }

    private static int end(CommandSourceStack source) {
        Maintenance m = DotMaintenance.current();
        boolean going = m.active() != null;
        if (m.end(Instant.now()) == null) {
            source.sendFailure(Component.literal("끝낼 점검이 없습니다."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal(going ? "점검을 끝냈습니다." : "예정한 점검을 취소했습니다."), true);
        return 1;
    }
}
