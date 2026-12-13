package com.example.simplerpg.util;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;

import java.time.Duration;

/** MiniMessage 메시지 헬퍼 */
public final class Msg {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<gray>[<gold>RPG</gold>]</gray> ";

    private Msg() {}

    public static Component mm(String text) {
        return MM.deserialize(text);
    }

    /** 아이템 이름·설명용: 기본 기울임꼴 제거 */
    public static Component item(String text) {
        return MM.deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    public static void send(Audience to, String text) {
        to.sendMessage(mm(PREFIX + text));
    }

    public static void broadcast(String text) {
        Bukkit.getServer().sendMessage(mm(PREFIX + text));
    }

    public static void actionBar(Audience to, String text) {
        to.sendActionBar(mm(text));
    }

    public static void title(Audience to, String title, String subtitle) {
        to.showTitle(Title.title(mm(title), mm(subtitle),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(3), Duration.ofMillis(500))));
    }
}
