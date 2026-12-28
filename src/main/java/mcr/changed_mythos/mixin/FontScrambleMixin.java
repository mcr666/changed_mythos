package mcr.changed_mythos.mixin;

import mcr.changed_mythos.client.GibberishText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 致盲缰绳乱码：穿戴致盲缰绳时，本客户端所有经 {@code Font} 渲染的文字
 * （聊天、GUI、物品名、tooltip 等）在绘制前追加 §k 变为原版跳动乱码。
 * FormattedCharSequence 路径逐字符补混淆样式（保留原样式颜色）；
 * String 路径直接在文本前追加 §k 并改走乱码后的 FormattedCharSequence 重载。
 */
@Mixin(Font.class)
public abstract class FontScrambleMixin {
    @ModifyVariable(
            method = "drawInternal(Lnet/minecraft/util/FormattedCharSequence;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;II)I",
            at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence changedMythos$scramble(FormattedCharSequence text) {
        return GibberishText.shouldScramble() ? GibberishText.scramble(text) : text;
    }

    @Inject(
            method = "drawInternal(Ljava/lang/String;FFIZLorg/joml/Matrix4f;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/gui/Font$DisplayMode;IIZ)I",
            at = @At("HEAD"), cancellable = true)
    private void changedMythos$scramblePlain(String text, float x, float y, int color, boolean shadow, Matrix4f pose,
                                             MultiBufferSource bufferSource, Font.DisplayMode mode,
                                             int backgroundColor, int packedLight, boolean mirror,
                                             CallbackInfoReturnable<Integer> cir) {
        if (text != null && GibberishText.shouldScramble()) {
            cir.setReturnValue(((Font) (Object) this).drawInBatch(
                    GibberishText.scramble(text),
                    x, y, color, shadow, pose, bufferSource, mode, backgroundColor, packedLight));
        }
    }
}
