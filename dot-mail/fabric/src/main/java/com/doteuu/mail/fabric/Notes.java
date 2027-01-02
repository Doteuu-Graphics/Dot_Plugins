package com.doteuu.mail.fabric;

import com.doteuu.mail.api.MailApi;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** What players are told in the chat. */
final class Notes {
    private Notes() {
    }

    private static MutableComponent mail(String text) {
        return Component.empty().append(Component.literal("[메일] ").withStyle(ChatFormatting.YELLOW)).append(text);
    }

    private static Component button(String text, String command) {
        return Component.literal(" [" + text + "]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command))));
    }

    static void arrived(ServerPlayer player, MailApi.Letter l) {
        player.sendSystemMessage(mail("새 메일이 왔습니다: " + l.title() + (l.waiting() ? " (아이템이 들어 있습니다)" : "")).append(button("열기", "/메일 열기 " + l.id())));
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.MASTER, 0.6f, 1);
    }

    /** For somebody who has just come in. */
    static void waiting(ServerPlayer player) {
        var letters = DotMail.API.letters(player);
        long unread = letters.stream().filter(l -> !l.read()).count();
        long items = letters.stream().filter(MailApi.Letter::waiting).count();
        if (unread + items > 0) {
            player.sendSystemMessage(mail(unread > 0 ? "안 읽은 메일이 " + unread + "통 있습니다." : "받지 않은 아이템이 메일 " + items + "통에 남아 있습니다.")
                .append(button("메일함", "/메일")));
        }
    }

    static void taken(ServerPlayer player, MailApi.Claim claim) {
        String text = claim.given() > 0 ? "아이템 " + claim.given() + "개를 받았습니다." + (claim.problem() == null ? "" : " " + claim.problem()) : claim.problem();
        player.sendSystemMessage(mail(text));
        if (claim.given() > 0) {
            player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.MASTER, 0.5f, 1);
        }
    }

    static void whole(ServerPlayer player, MailApi.Letter l) {
        player.sendSystemMessage(mail(l.title()).append(l.from().isEmpty() ? "" : " — " + l.from()).append("\n" + l.body()));
    }
}
