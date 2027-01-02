package com.doteuu.dottranslate.dev;

import static com.doteuu.testkit.Game.MC;

import com.doteuu.testkit.Game;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;

public final class TranslateTest implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // the title screen counts only once the first loading is over
        Thread.ofPlatform().daemon().start(() -> {
            while (Minecraft.getInstance() == null || !Minecraft.getInstance().isGameLoadFinished()) LockSupport.parkNanos(50_000_000);
            Game.start(Boolean.getBoolean("test.pack") ? PackTest::play : TranslateTest::play);
        });
    }

    private static void play(Game game) throws Exception {
        game.newWorld(GameType.CREATIVE);
        game.check("a written out name is shown in Korean", "시험 간호사", game.client(() -> Component.literal("Test Nurse").getString()));
        game.check("the server still sees what was written", "Test Nurse", game.server(() -> Component.literal("Test Nurse").getString()));
        game.check("other text stays", "Test Nurses", game.client(() -> Component.literal("Test Nurses").getString()));
        game.check("a word inside a sentence", "시험 작가이(가) 씀", game.client(() -> Component.translatable("book.byAuthor", "Test Author").getString()));

        game.check("a text for a key nobody translated", "시험 간호사", game.client(() -> Component.translatableWithFallback("test.nobody", "Test Nurse").getString()));
        game.check("a key that is translated stays", "시험 막대기", game.client(() -> Component.translatableWithFallback("item.minecraft.stick", "Test Nurse").getString()));
        game.check("a translation that is already there", "시험 막대기", game.client(() -> Component.translatable("item.minecraft.stick").getString()));

        game.server(() -> {
            ServerPlayer player = game.player("Tester");
            var level = player.serverLevel();
            BlockPos at = player.blockPosition().south(2).above();
            level.setBlockAndUpdate(at, Blocks.OAK_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.StandingSignBlock.ROTATION, 8));
            SignBlockEntity sign = (SignBlockEntity) level.getBlockEntity(at);
            sign.updateText(text -> text.setMessage(1, Component.literal("Test Only"))
                .setMessage(2, Component.empty().append(Component.literal("⚠ ")).append(Component.literal("TEST ").withStyle(s -> s.withColor(0xff0000))).append("⚠")), true);
            var villager = EntityType.VILLAGER.create(level);
            villager.setNoAi(true);
            villager.setCustomName(Component.literal("Test Nurse"));
            villager.setCustomNameVisible(true);
            villager.moveTo(at.getX() + 1.5, at.getY() - 1, at.getZ() + 1.5, 180, 0);
            level.addFreshEntity(villager);
            player.teleportTo(level, player.getX(), player.getY(), player.getZ(), 0, 0);
            return null;
        });
        game.pause(2500);
        game.shot("sign-and-name");
        game.check("the sign keeps its text", "Test Only", game.server(() -> {
            BlockPos at = game.player("Tester").blockPosition().south(2).above();
            return ((SignBlockEntity) game.player("Tester").serverLevel().getBlockEntity(at)).getFrontText().getMessage(1, false).getString();
        }));

        List<Component> pages = List.of(Component.literal("§l001:§r Test\nFirst page."),
            Component.literal("The path to ").append(Component.literal("Test").withStyle(s -> s.withColor(0x00aaaa))).append(" is open."),
            Component.literal("Not translated."));
        var access = new BookViewScreen.BookAccess(pages);
        game.check("a page", "§l001:§r 시험\n첫 쪽입니다.", game.client(() -> access.getPage(0).getString()));
        game.check("a page of several colours", "시험 지방으로 가는 길이 열렸습니다.", game.client(() -> access.getPage(1).getString()));
        game.check("another page stays", "Not translated.", game.client(() -> access.getPage(2).getString()));
        game.open(new BookViewScreen(access));
        game.run(() -> ((BookViewScreen) MC.screen).setPage(1));
        game.pause(300);
        game.shot("book");
        // what is edited is the text as it was written; an open book pauses the game
        game.open(null);
        game.server(() -> {
            ServerPlayer player = game.player("Tester");
            BlockPos at = player.blockPosition().south(2).above();
            ((SignBlockEntity) player.serverLevel().getBlockEntity(at)).updateText(text -> text.setMessage(0, Component.literal("Test Nurse")), true);
            ItemStack renamed = new ItemStack(Items.PAPER);
            renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Test Nurse"));
            player.getInventory().setItem(9, renamed);
            return null;
        });
        game.until("the sign on this side", 10, () -> MC.level.getBlockEntity(MC.player.blockPosition().south(2).above()) instanceof SignBlockEntity sign
            && !sign.getFrontText().getMessage(0, false).getString().isEmpty());
        game.check("a sign is edited as it was written", "Test Nurse", game.client(() -> {
            BlockPos at = MC.player.blockPosition().south(2).above();
            var screen = new SignEditScreen((SignBlockEntity) MC.level.getBlockEntity(at), true, false);
            for (var field : AbstractSignEditScreen.class.getDeclaredFields()) {
                if (field.getType() == String[].class) {
                    field.setAccessible(true);
                    return ((String[]) field.get(screen))[0];
                }
            }
            return null;
        }));
        game.server(() -> game.player("Tester").openMenu(new SimpleMenuProvider((id, bag, p) -> new AnvilMenu(id, bag), Component.literal("anvil"))));
        game.until("the anvil", 10, () -> MC.screen instanceof AnvilScreen);
        game.run(() -> MC.gameMode.handleInventoryMouseClick(MC.player.containerMenu.containerId, 3, 0, ClickType.QUICK_MOVE, MC.player));
        game.pause(500);
        game.check("an item is renamed from the name it has", "Test Nurse", game.client(() -> MC.screen.children().stream()
            .filter(EditBox.class::isInstance).map(w -> ((EditBox) w).getValue()).findAny().orElse("no box")));
        game.shot("anvil");
        game.run(() -> MC.player.closeContainer());
        ItemStack named = new ItemStack(Items.PAPER);
        named.set(DataComponents.ITEM_NAME, Component.literal("Test Nurse"));
        game.check("an item's name", "시험 간호사", game.client(() -> named.getHoverName().getString()));
    }
}
