package com.doteuu.mail.fabric;

import com.doteuu.mail.api.MailApi;
import com.doteuu.mail.fabric.mixin.PlayerListAccess;
import com.doteuu.mail.logic.Mail;
import com.doteuu.mail.logic.PostOffice;
import com.doteuu.mail.logic.Taken;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What players do with their letters. */
final class Mailbox implements MailApi {
    private static final Codec<Taken> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.listOf().xmap(Set::copyOf, l -> l.stream().sorted().toList()).fieldOf("read").forGetter(Taken::read),
        Codec.unboundedMap(Codec.STRING, Codec.INT.listOf()).fieldOf("items").forGetter(Taken::items)).apply(i, Taken::new));
    /** In the player's own file, written in one go with the inventory. */
    private static final AttachmentType<Taken> TAKEN = AttachmentRegistry.create(ResourceLocation.fromNamespaceAndPath("dot_mail", "taken"),
        b -> b.persistent(CODEC).copyOnDeath());

    /** Null while no server runs, or when its mail could not be read. */
    PostOffice office;
    final List<BiConsumer<ServerPlayer, Letter>> listeners = new ArrayList<>();

    static Item item(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        return key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key); // air when there is none
    }

    void joined(ServerPlayer player) {
        office.joined(player.getUUID(), player.getGameProfile().getName());
        Taken taken = player.hasAttached(TAKEN) ? taken(player) : office.remembered(player.getUUID());
        Taken rest = taken.without(office.gone());
        if (rest != taken(player)) {
            player.setAttached(TAKEN, rest);
        }
        office.count(player.getUUID(), rest);
    }

    private static Taken taken(ServerPlayer player) {
        return player.getAttachedOrElse(TAKEN, Taken.NOTHING);
    }

    private void keep(ServerPlayer player, Taken taken) {
        player.setAttached(TAKEN, taken);
        office.count(player.getUUID(), taken);
    }

    private List<Mail> mails(ServerPlayer player) {
        return office == null ? List.of() : office.mailbox(player.getUUID(), Instant.now());
    }

    private Mail find(ServerPlayer player, String id) {
        return mails(player).stream().filter(m -> m.id().equals(id)).findAny().orElse(null);
    }

    static Letter letter(Mail m, Taken taken) {
        List<Integer> left = taken.left(m);
        List<MailApi.Attached> items = new ArrayList<>();
        for (int i = 0; i < left.size(); i++) {
            items.add(new MailApi.Attached(m.items().get(i).id(), m.items().get(i).count(), left.get(i)));
        }
        return new Letter(m.id(), m.from(), m.title(), m.body(), m.sentAt(), m.expiresAt(), taken.hasRead(m), List.copyOf(items));
    }

    @Override
    public List<Letter> letters(ServerPlayer player) {
        Taken taken = taken(player);
        return mails(player).stream().map(m -> letter(m, taken)).toList();
    }

    @Override
    public int unread(ServerPlayer player) {
        Taken taken = taken(player);
        return (int) mails(player).stream().filter(m -> !taken.hasRead(m)).count();
    }

    @Override
    public boolean read(ServerPlayer player, String id) {
        Mail mail = find(player, id);
        if (mail != null && !taken(player).hasRead(mail)) {
            keep(player, taken(player).reading(mail));
        }
        return mail != null;
    }

    @Override
    public Claim claim(ServerPlayer player, String id) {
        Mail mail = find(player, id);
        return mail == null ? new Claim(0, 0, "지금은 열 수 없는 메일입니다. 기간이 지났거나 취소됐습니다.") : take(player, List.of(mail));
    }

    @Override
    public Claim claimAll(ServerPlayer player) {
        List<Mail> mails = new ArrayList<>(mails(player));
        Collections.reverse(mails);
        return take(player, mails);
    }

    @Override
    public void onArrival(BiConsumer<ServerPlayer, Letter> listener) {
        listeners.add(listener);
    }

    private Claim take(ServerPlayer player, List<Mail> mails) {
        // what goes into the inventory of somebody who has just died is lost
        if (!player.isAlive()) {
            return new Claim(0, 0, "쓰러져 있을 때는 받을 수 없습니다.");
        }
        int given = 0;
        int left = 0;
        boolean missing = false;
        for (Mail mail : mails) {
            List<Integer> waiting = taken(player).left(mail);
            if (waiting.stream().allMatch(n -> n == 0)) {
                continue;
            }
            List<Integer> now = new ArrayList<>(Collections.nCopies(waiting.size(), 0));
            for (int i = 0; i < waiting.size(); i++) {
                Item item = item(mail.items().get(i).id());
                int n = item == Items.AIR ? 0 : Math.min(waiting.get(i), room(player.getInventory(), new ItemStack(item)));
                missing |= item == Items.AIR && waiting.get(i) > 0;
                now.set(i, n);
                if (n > 0) {
                    // written down first: should anything fail half way, nothing can be taken twice
                    List<Integer> one = new ArrayList<>(Collections.nCopies(waiting.size(), 0));
                    one.set(i, n);
                    keep(player, taken(player).taking(mail, one));
                    put(player, item, n);
                }
                given += n;
                left += waiting.get(i) - n;
            }
            if (now.stream().anyMatch(n -> n > 0)) {
                keep(player, taken(player).reading(mail));
                DotMail.LOG.info("{} took {} of {} from mail {}", player.getGameProfile().getName(), now, mail.items(), mail.id());
            }
        }
        if (given > 0) {
            // both halves reach the disk together now, not with the next autosave
            ((PlayerListAccess) player.server.getPlayerList()).dotmail$save(player);
        }
        String problem = left > 0 ? missing ? "이 서버에서 없어진 아이템은 받을 수 없습니다." : "가방이 꽉 찼습니다. 남은 아이템은 메일에 그대로 있습니다."
            : given == 0 ? "받을 아이템이 없습니다." : null;
        return new Claim(given, left, problem);
    }

    /** How many fit into the bag itself. Asked before giving, because the game throws the rest away in creative mode. */
    private static int room(Inventory bag, ItemStack kind) {
        int room = 0;
        int most = Math.min(bag.getMaxStackSize(), kind.getMaxStackSize());
        for (ItemStack slot : bag.items) {
            room += slot.isEmpty() ? most : ItemStack.isSameItemSameComponents(slot, kind) ? Math.max(0, most - slot.getCount()) : 0;
        }
        return room;
    }

    private static void put(ServerPlayer player, Item item, int count) {
        int most = new ItemStack(item).getMaxStackSize();
        for (int rest = count; rest > 0; rest -= most) {
            ItemStack stack = new ItemStack(item, Math.min(rest, most));
            player.getInventory().add(stack);
            if (!stack.isEmpty()) {
                player.drop(stack, false); // another mod had its own idea of the bag
            }
        }
    }
}
