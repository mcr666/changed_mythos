package mcr.changed_mythos.client;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import mcr.changed_mythos.handler.RestraintAccessories;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * 致盲缰绳的文字乱码效果：不新增任何字符，直接给原有文本的字母字符追加
 * 原版混淆（obfuscated）样式——原版混淆每帧从字体的同宽度字形桶中随机取
 * 字形，呈现为逐帧跳动的乱码；数字、符号与空白保留可读（便于辨认血量、
 * 坐标等），纯数字 / 符号段落不乱码。
 */
public final class GibberishText {

    private GibberishText() {
    }

    /** 当前客户端玩家是否应看到乱码（存活且非旁观、穿戴致盲缰绳）。 */
    public static boolean shouldScramble() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && RestraintAccessories.reinActive(mc.player);
    }

    /** 给原有文本中的字母字符追加原版混淆样式（不改变文本内容与长度）。 */
    public static FormattedCharSequence scramble(FormattedCharSequence original) {
        IntList points = new IntArrayList();
        List<Style> styles = new ArrayList<>();
        original.accept((index, style, codePoint) -> {
            points.add(codePoint);
            styles.add(style == null ? Style.EMPTY : style);
            return true;
        });
        boolean hasLetter = false;
        for (int i = 0; i < points.size() && !hasLetter; i++) {
            hasLetter = Character.isLetter(points.getInt(i));
        }
        // 纯数字 / 符号 / 空白的段落保留原样
        if (!hasLetter) {
            return original;
        }
        return visitor -> {
            int index = 0;
            for (int i = 0; i < points.size(); i++) {
                int codePoint = points.getInt(i);
                Style style = styles.get(i);
                // 仅字母字符加原版混淆（每帧随机同宽字形 → 跳动乱码）
                if (Character.isLetter(codePoint)) {
                    style = style.withObfuscated(true)
                            .withHoverEvent(null).withClickEvent(null);
                }
                if (!visitor.accept(index, style, codePoint)) {
                    return false;
                }
                index += Character.charCount(codePoint);
            }
            return true;
        };
    }
}
