package mcr.changed_mythos.client;

import mcr.changed_mythos.handler.RestraintAccessories;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

/**
 * 致盲缰绳的文字乱码效果：相当于在文本前追加 §k——所有字符（含数字 / 符号）
 * 均为原版混淆样式，原版混淆每帧从字体的同宽度字形桶中随机取字形，呈现为
 * 逐帧跳动的乱码。FormattedCharSequence 路径逐字符补混淆样式（保留原样式颜色）；
 * String 路径直接追加 §k 后经 Component 解析格式化代码（保留原有颜色代码）。
 */
public final class GibberishText {

    private GibberishText() {
    }

    /** 当前客户端玩家是否应看到乱码（存活且非旁观、穿戴致盲缰绳）。 */
    public static boolean shouldScramble() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && RestraintAccessories.reinActive(mc.player);
    }

    /** 相当于在文本前追加 §k：所有字符改为原版混淆（每帧随机同宽字形 → 跳动乱码）。 */
    public static FormattedCharSequence scramble(FormattedCharSequence original) {
        return visitor -> original.accept((index, style, codePoint) -> visitor.accept(index,
                (style == null ? Style.EMPTY : style).withObfuscated(true)
                        .withHoverEvent(null).withClickEvent(null),
                codePoint));
    }

    /** String 路径：直接在文本前追加 §k（经 Component 解析格式化代码，保留原有颜色代码）。 */
    public static FormattedCharSequence scramble(String text) {
        return Component.literal("§k" + text).getVisualOrderText();
    }
}
