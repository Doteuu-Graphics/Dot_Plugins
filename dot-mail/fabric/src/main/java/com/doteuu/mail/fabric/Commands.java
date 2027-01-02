package com.doteuu.mail.fabric;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.string;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.doteuu.mail.logic.Mail;
import com.doteuu.mail.logic.Order;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** {@code /메일}: everybody's mailbox; operators can also write without the server engine. */
final class Commands {
    private static final int OPERATOR = 3;

    private Commands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        add(dispatcher, "메일", "열기", "받기", "보내기", "모두");
        add(dispatcher, "mail", "open", "take", "send", "all");
    }

    private static void add(CommandDispatcher<CommandSourceStack> dispatcher, String root, String open, String take, String send, String all) {
        dispatcher.register(literal(root)
            .executes(c -> open(c, null))
            .then(literal(open).then(argument("번호", word()).executes(c -> open(c, getString(c, "번호")))))
            .then(literal(take).executes(c -> {
                ServerPlayer player = player(c);
                Notes.taken(player, DotMail.API.claimAll(player));
                return 1;
            }))
            .then(literal(send).requires(s -> s.hasPermission(OPERATOR))
                .then(letter(literal(all), c -> null))
                .then(letter(argument("이름", word()).suggests((c, b) -> SharedSuggestionProvider.suggest(c.getSource().getOnlinePlayerNames(), b)),
                    c -> getString(c, "이름")))));
    }

    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T letter(T to, Function<CommandContext<CommandSourceStack>, String> name) {
        return to.then(argument("\"제목\"", string()).then(argument("\"내용\"", string())
            .executes(c -> send(c, name.apply(c), List.of()))
            .then(argument("아이템", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), b))
                .executes(c -> send(c, name.apply(c), List.of(new Mail.Attachment(ResourceLocationArgument.getId(c, "아이템").toString(), 1))))
                .then(argument("개수", integer(1, 6400))
                    .executes(c -> send(c, name.apply(c), List.of(new Mail.Attachment(ResourceLocationArgument.getId(c, "아이템").toString(), getInteger(c, "개수")))))))));
    }

    private static ServerPlayer player(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return c.getSource().getPlayerOrException();
    }

    private static int open(CommandContext<CommandSourceStack> c, String letter) throws CommandSyntaxException {
        ServerPlayer player = player(c);
        if (DotMail.API.office == null) {
            c.getSource().sendFailure(Component.literal("지금은 메일을 쓸 수 없습니다. 서버 기록을 확인해 주십시오."));
            return 0;
        }
        MailMenu.open(player, letter);
        return 1;
    }

    private static int send(CommandContext<CommandSourceStack> c, String name, List<Mail.Attachment> items) {
        Instant now = Instant.now();
        Mail mail = new Mail("game-" + now.toEpochMilli(), c.getSource().getPlayer() == null ? "서버" : c.getSource().getTextName(), Order.clean(getString(c, "\"제목\"")), Order.clean(getString(c, "\"내용\"")),
            name == null, name == null ? List.of() : List.of(name), items, now, null);
        try {
            if (DotMail.API.office == null) {
                throw new IOException("no mail on this server");
            }
            DotMail.API.office.send(mail, now);
        } catch (Order.Refused | IOException e) {
            c.getSource().sendFailure(Component.literal("보내지 못했습니다: " + e.getMessage()));
            return 0;
        }
        DotMail.deliver(c.getSource().getServer(), mail);
        c.getSource().sendSuccess(() -> Component.literal((name == null ? "모두" : name) + "에게 메일을 보냈습니다."), true);
        return 1;
    }
}
