package mcr.changed_mythos.mixin;

import mcr.changed_mythos.client.GibberishText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 致盲缰绳乱码（自 SSC-Extras DrakeFeralTextMixin 移植）：穿戴致盲缰绳时，
 * 本客户端所有经 {@code Font} 渲染的文字（聊天、GUI、物品名、tooltip 等）
 * 在绘制前整段转为乱码。FormattedCharSequence 路径直接改写参数；
 * String 路径在方法头取消并改走乱码后的 FormattedCharSequence 重载。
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
                    GibberishText.scramble(FormattedCharSequence.forward(text, Style.EMPTY)),
                    x, y, color, shadow, pose, bufferSource, mode, backgroundColor, packedLight));
        }
    }
}
