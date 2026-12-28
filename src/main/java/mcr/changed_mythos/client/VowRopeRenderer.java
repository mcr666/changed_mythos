package mcr.changed_mythos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.network.VowNetwork;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.UUID;

/**
 * 契约之证拴绳渲染（参照 ssc-extras 的 DrakeLeashRenderer）：
 * 在实体渲染之后，为每条拴缚记录绘制一条从栏杆方块中心到被拴玩家胸口的原版栓绳样式绳子
 * （下坠曲线、双面窄带、沿绳插值光照）。数据来自服务端广播的 {@link VowNetwork.SyncBindingsPacket}。
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VowRopeRenderer {
    /** 绳子分段数（与 ssc-extras 一致） */
    private static final int SEGMENTS = 24;
    /** 绳子渲染距离（格，超出不绘制） */
    private static final double RENDER_DISTANCE = 128.0D;

    private VowRopeRenderer() {
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Map<UUID, VowNetwork.BindingEntry> bindings = VowClientRestraint.getBindings();
        if (bindings.isEmpty()) {
            return;
        }
        Camera camera = event.getCamera();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        boolean rendered = false;
        for (Entity entity : level.entitiesForRendering()) {
            VowNetwork.BindingEntry binding = bindings.get(entity.getUUID());
            if (binding == null || !binding.dimension().equals(level.dimension())) {
                continue;
            }
            // 锚点方块中心 → 被拴实体胸口（插值位置），玩家与生物通用
            Vec3 start = Vec3.atCenterOf(binding.pos());
            Vec3 end = entity.getPosition(partialTick).add(0.0D, entity.getBbHeight() * 0.75D, 0.0D);
            if (start.distanceToSqr(camera.getPosition()) > RENDER_DISTANCE * RENDER_DISTANCE) {
                continue;
            }
            renderRope(level, poseStack, buffers.getBuffer(RenderType.leash()), camera, start, end);
            rendered = true;
        }
        if (rendered) {
            buffers.endBatch(RenderType.leash());
        }
    }

    private static void renderRope(Level level, PoseStack poseStack, VertexConsumer buffer, Camera camera, Vec3 start, Vec3 end) {
        Vec3 relative = start.subtract(camera.getPosition());
        poseStack.pushPose();
        poseStack.translate(relative.x, relative.y, relative.z);
        line(level, poseStack, buffer, start, end);
        poseStack.popPose();
    }

    /** 复刻原版 / ssc-extras 的栓绳几何：世界坐标取光照，矩阵原点需已在起点。 */
    private static void line(Level level, PoseStack poseStack, VertexConsumer buffer, Vec3 start, Vec3 end) {
        Vec3 delta = end.subtract(start);
        float x = (float) delta.x;
        float y = (float) delta.y;
        float z = (float) delta.z;
        float width = 0.0125F / Math.max(0.001F, Mth.sqrt(x * x + z * z));
        BlockPos from = BlockPos.containing(start);
        BlockPos to = BlockPos.containing(end);
        int blockFrom = level.getBrightness(LightLayer.BLOCK, from);
        int blockTo = level.getBrightness(LightLayer.BLOCK, to);
        int skyFrom = level.getBrightness(LightLayer.SKY, from);
        int skyTo = level.getBrightness(LightLayer.SKY, to);
        for (int i = 0; i <= SEGMENTS; i++) {
            segment(buffer, poseStack.last().pose(), x, y, z, z * width, x * width, i, false,
                    blockFrom, blockTo, skyFrom, skyTo);
        }
        for (int i = SEGMENTS; i >= 0; i--) {
            segment(buffer, poseStack.last().pose(), x, y, z, z * width, x * width, i, true,
                    blockFrom, blockTo, skyFrom, skyTo);
        }
    }

    private static void segment(VertexConsumer buffer, Matrix4f matrix, float x, float y, float z,
                                float sideX, float sideZ, int i, boolean reverse,
                                int blockFrom, int blockTo, int skyFrom, int skyTo) {
        float t = i / (float) SEGMENTS;
        int light = LightTexture.pack((int) Mth.lerp(t, blockFrom, blockTo), (int) Mth.lerp(t, skyFrom, skyTo));
        float shade = i % 2 == (reverse ? 1 : 0) ? 0.7F : 1.0F;
        float height = y > 0.0F ? y * t * t : y - y * (1.0F - t) * (1.0F - t);
        float offset = reverse ? 0.0F : 0.025F;
        buffer.vertex(matrix, x * t - sideX, height + offset, z * t + sideZ)
                .color(0.5F * shade, 0.4F * shade, 0.3F * shade, 1.0F).uv2(light).endVertex();
        buffer.vertex(matrix, x * t + sideX, height + 0.025F - offset, z * t - sideZ)
                .color(0.5F * shade, 0.4F * shade, 0.3F * shade, 1.0F).uv2(light).endVertex();
    }
}
