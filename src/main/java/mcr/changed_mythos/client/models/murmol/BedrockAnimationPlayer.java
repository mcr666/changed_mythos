package mcr.changed_mythos.client.models.murmol;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.WeakHashMap;

/**
 * 轻量 Bedrock 关键帧动画播放器（MurmolMod 移植，复刻 FeralBedrockPlayerAnimator 语义）。
 * 仅支持本项目的动画数据形态：rotation/position 通道、常量数组或 {时间: 数组} 关键帧、线性插值。
 * 约定：
 *  - rotation/position 均按 bedrock 原始单位存储（度 / 模型像素），骨骼应用时转换为弧度；
 *  - 六大骨骼与附加骨骼的通道由 apply() 应用到模型部件（相对绑定位姿）；
 *  - "body" 包裹骨骼的位移/旋转/缩放不在骨骼层处理，由渲染器在 PoseStack 上施加
 *    （复刻 Murmol applyBodyRenderTransform：在世界坐标系下绕髋部枢轴 (0,0.75,0) 变换），
 *    渲染器通过 samplePosition/sampleRotation/sampleScale 采样 body 通道。
 */
public class BedrockAnimationPlayer {
    private static final Map<ResourceLocation, BedrockAnimationPlayer> LOADED = new HashMap<>();

    /** 动画切换过渡时长（tick），复刻 Murmol TRANSITION_TICKS。 */
    private static final float TRANSITION_TICKS = 4.0F;

    /** 按实体 + 通道槽位（core/tail）记录的播放状态，用于切换动画时的过渡混合。 */
    private static final Map<LivingEntity, Map<String, PlaybackState>> PLAYBACK_STATES = new WeakHashMap<>();

    private static final class PlaybackState {
        String current;
        float currentTime;
        String previous;
        float previousTime;
        float transitionStartAge;
    }

    /** 单通道关键帧序列。 */
    private static class Channel {
        final TreeMap<Float, Vector3f> frames = new TreeMap<>();

        Vector3f sample(float t) {
            if (frames.isEmpty()) {
                return new Vector3f(0, 0, 0);
            }
            Map.Entry<Float, Vector3f> floor = frames.floorEntry(t);
            Map.Entry<Float, Vector3f> ceiling = frames.ceilingEntry(t);
            if (floor == null) {
                return new Vector3f(ceiling.getValue());
            }
            if (ceiling == null || floor.getKey().floatValue() == ceiling.getKey().floatValue()) {
                return new Vector3f(floor.getValue());
            }
            float a = (t - floor.getKey()) / (ceiling.getKey() - floor.getKey());
            return new Vector3f(floor.getValue()).lerp(ceiling.getValue(), a);
        }
    }

    private static class BoneAnim {
        Channel rot;
        Channel pos;
    }

    private static class Animation {
        float length;
        boolean loop;
        final Map<String, BoneAnim> bones = new HashMap<>();
    }

    private final Map<String, Animation> animations = new HashMap<>();

    public static BedrockAnimationPlayer get(ResourceLocation rl) {
        return LOADED.computeIfAbsent(rl, r -> load(r));
    }

    private static BedrockAnimationPlayer load(ResourceLocation rl) {
        BedrockAnimationPlayer player = new BedrockAnimationPlayer();
        try {
            Optional<Resource> res = Minecraft.getInstance().getResourceManager().getResource(rl);
            if (res.isEmpty()) {
                return player;
            }
            try (InputStreamReader reader = new InputStreamReader(res.get().open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject anims = root.getAsJsonObject("animations");
                for (Map.Entry<String, JsonElement> animEntry : anims.entrySet()) {
                    Animation anim = new Animation();
                    JsonObject a = animEntry.getValue().getAsJsonObject();
                    if (a.has("animation_length")) {
                        anim.length = a.get("animation_length").getAsFloat();
                    }
                    anim.loop = a.has("loop") && a.get("loop").getAsBoolean();
                    JsonObject bones = a.getAsJsonObject("bones");
                    for (Map.Entry<String, JsonElement> boneEntry : bones.entrySet()) {
                        BoneAnim ba = new BoneAnim();
                        JsonObject channels = boneEntry.getValue().getAsJsonObject();
                        if (channels.has("rotation")) {
                            ba.rot = parseChannel(channels.get("rotation"));
                        }
                        if (channels.has("position")) {
                            ba.pos = parseChannel(channels.get("position"));
                        }
                        if (ba.rot != null || ba.pos != null) {
                            anim.bones.put(boneEntry.getKey(), ba);
                        }
                    }
                    player.animations.put(animEntry.getKey(), anim);
                }
            }
        } catch (Exception e) {
            // 资源缺失或格式不符时保持空播放器，模型回退到 AnimatorPresets 行为
        }
        return player;
    }

    private static Channel parseChannel(JsonElement element) {
        Channel channel = new Channel();
        if (element.isJsonArray()) {
            channel.frames.put(0.0F, parseVec(element.getAsJsonArray()));
        } else if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : element.getAsJsonObject().entrySet()) {
                channel.frames.put(e.getKey().isEmpty() ? 0.0F : Float.parseFloat(e.getKey()),
                        parseVec(e.getValue().getAsJsonArray()));
            }
        }
        return channel;
    }

    private static Vector3f parseVec(JsonArray array) {
        return new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat());
    }

    /**
     * 播放指定动画（带按实体的过渡混合，复刻 Murmol FeralBedrockPlayerAnimator 语义）：
     *  1. 先把所有映射骨骼复位到绑定位姿（对应 resetPlayerParts）——未被当前动画覆盖的
     *     通道不再残留上一帧/上一个动画的姿态（修复 idle 缺 rotation 通道时腿部冻结在 walk 姿态）；
     *  2. 施加当前动画通道；
     *  3. 动画切换时与上一个动画在切换瞬间的冻结姿态做 4 tick 线性混合（对应 AnimationTransition）。
     *
     * @param slot 通道槽位名（core/tail 等独立混合的动画层）
     */
    public void apply(LivingEntity entity, String slot, String name, float timeSec,
                      Map<String, List<ModelPart>> mapping, Map<ModelPart, PartPose> base, float ageInTicks) {
        PlaybackState state = PLAYBACK_STATES.computeIfAbsent(entity, e -> new HashMap<>())
                .computeIfAbsent(slot, s -> new PlaybackState());
        if (!name.equals(state.current)) {
            state.previous = state.current;
            state.previousTime = state.currentTime;
            state.current = name;
            state.transitionStartAge = ageInTicks;
        }
        state.currentTime = timeSec;
        float alpha = 1.0F;
        if (state.previous != null && animations.containsKey(state.previous)) {
            alpha = Mth.clamp((ageInTicks - state.transitionStartAge) / TRANSITION_TICKS, 0.0F, 1.0F);
            if (alpha >= 1.0F) {
                state.previous = null;
            }
        } else {
            state.previous = null;
        }
        applyChannels(state.current, timeSec, state.previous, state.previousTime, alpha, mapping, base);
    }

    /** 通道写入：复位 + 当前/上一动画混合采样（上一侧可缺省）。
     *  复位范围仅限当前/上一动画实际包含的骨骼（对应 Murmol resetPlayerParts 只复位六大核心骨骼），
     *  避免多槽位（core/tail）分层驱动时后一个槽位把前一个槽位的姿态刷掉。 */
    private void applyChannels(String name, float timeSec, String previous, float previousTime, float alpha,
                               Map<String, List<ModelPart>> mapping, Map<ModelPart, PartPose> base) {
        Animation anim = animations.get(name);
        Animation prevAnim = previous == null ? null : animations.get(previous);
        if (anim == null && prevAnim == null) {
            return;
        }
        // 复位：当前/上一动画覆盖的骨骼回到绑定位姿（未被覆盖的骨骼保留其它槽位写入的姿态）
        for (Map.Entry<String, List<ModelPart>> e : mapping.entrySet()) {
            boolean covered = (anim != null && anim.bones.containsKey(e.getKey()))
                    || (prevAnim != null && prevAnim.bones.containsKey(e.getKey()));
            if (!covered) {
                continue;
            }
            for (ModelPart part : e.getValue()) {
                PartPose bp = base.get(part);
                if (bp != null) {
                    part.setPos(bp.x, bp.y, bp.z);
                    part.xRot = bp.xRot;
                    part.yRot = bp.yRot;
                    part.zRot = bp.zRot;
                }
            }
        }
        if (anim == null) {
            return;
        }
        float t = timeOf(name, timeSec);
        float prevT = previous == null ? 0.0F : timeOf(previous, previousTime);
        for (Map.Entry<String, List<ModelPart>> e : mapping.entrySet()) {
            BoneAnim ba = anim.bones.get(e.getKey());
            BoneAnim prevBa = prevAnim == null ? null : prevAnim.bones.get(e.getKey());
            if (ba == null && prevBa == null) {
                continue;
            }
            Vector3f rot = blended(ba != null && ba.rot != null ? ba.rot.sample(t) : null,
                    prevBa != null && prevBa.rot != null ? prevBa.rot.sample(prevT) : null, alpha);
            Vector3f pos = blended(ba != null && ba.pos != null ? ba.pos.sample(t) : null,
                    prevBa != null && prevBa.pos != null ? prevBa.pos.sample(prevT) : null, alpha);
            for (ModelPart part : e.getValue()) {
                PartPose bp = base.get(part);
                if (bp == null) {
                    continue;
                }
                if (rot != null) {
                    part.xRot = bp.xRot + (float) Math.toRadians(rot.x());
                    part.yRot = bp.yRot + (float) Math.toRadians(rot.y());
                    part.zRot = bp.zRot + (float) Math.toRadians(rot.z());
                }
                if (pos != null) {
                    // bedrock position Y 轴向上，模型坐标系 Y 轴向下：与 Murmol applyPosition 一致取反 Y
                    part.setPos(bp.x + pos.x(), bp.y - pos.y(), bp.z + pos.z());
                }
            }
        }
    }

    /** 两侧采样可为 null（缺通道）：单侧缺失按 0 值参与混合，双侧缺失返回 null（保持绑定位姿）。 */
    private static Vector3f blended(Vector3f current, Vector3f previous, float alpha) {
        if (current == null && previous == null) {
            return null;
        }
        Vector3f from = previous == null ? new Vector3f(0, 0, 0) : previous;
        Vector3f to = current == null ? new Vector3f(0, 0, 0) : current;
        return from.lerp(to, alpha);
    }

    /** 当前动画是否驱动指定骨骼的旋转通道（决定是否叠加原版视线跟随）。 */
    public boolean hasRotationChannel(String name, String bone) {
        Animation anim = animations.get(name);
        BoneAnim ba = anim == null ? null : anim.bones.get(bone);
        return ba != null && ba.rot != null;
    }

    /** 动画在 timeSec 处的（循环折算）采样时间。动画缺失时返回 0。 */
    public float timeOf(String name, float timeSec) {
        Animation anim = animations.get(name);
        if (anim == null || anim.length <= 0) {
            return 0.0F;
        }
        return anim.loop ? timeSec % anim.length : Math.min(timeSec, anim.length);
    }

    /** 采样指定动画某骨骼的位移（模型像素），无该骨骼/通道返回 null。 */
    public Vector3f samplePosition(String name, float timeSec) {
        Animation anim = animations.get(name);
        if (anim == null) {
            return null;
        }
        BoneAnim ba = anim.bones.get("body");
        if (ba == null || ba.pos == null) {
            return null;
        }
        return ba.pos.sample(timeOf(name, timeSec));
    }

    /** 采样指定动画某骨骼的旋转（度），无该骨骼/通道返回 null。 */
    public Vector3f sampleRotation(String name, String bone, float timeSec) {
        Animation anim = animations.get(name);
        if (anim == null) {
            return null;
        }
        BoneAnim ba = anim.bones.get(bone);
        if (ba == null || ba.rot == null) {
            return null;
        }
        return ba.rot.sample(timeOf(name, timeSec));
    }

    /** 采样指定动画某骨骼的缩放（缺省 1,1,1），无该骨骼/通道返回 null。 */
    public Vector3f sampleScale(String name, float timeSec) {
        return null; // 本项目动画未使用 scale 通道；保留接口与 Murmol 行为对齐
    }

    /** 采集部件绑定位姿的小工具。 */
    public static Map<ModelPart, PartPose> captureBases(List<ModelPart> parts) {
        Map<ModelPart, PartPose> map = new HashMap<>();
        for (ModelPart part : parts) {
            map.put(part, part.storePose());
        }
        return map;
    }

    /** 收集部件列表的小工具。 */
    public static List<ModelPart> parts(ModelPart... array) {
        List<ModelPart> list = new ArrayList<>(array.length);
        for (ModelPart p : array) {
            list.add(p);
        }
        return list;
    }
}
