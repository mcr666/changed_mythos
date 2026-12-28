package mcr.changed_mythos.client;

import mcr.changed_mythos.ChangedMythic;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 肉垫客户端状态与几何：维护各玩家的肉垫渲染标记（PadsNetwork 同步），并提供
 * 自 ssc-extras PawPadDeformation 移植的肉垫模型烘焙（normal / slim 各一套）：
 * 掌心 2.1×0.06×1.85 @ z0.775，三趾 0.75×0.06×1.1 @ z-1.1（x -0.875 + toe×0.87），
 * uv(u+4, v+9)，贴图 {@code textures/body_morph/pad.png}。渲染由 {@link PadsLayer} 执行。
 */
public final class PadsClient {
    private static final Map<UUID, Boolean> RENDER = new HashMap<>();
    public static final net.minecraft.resources.ResourceLocation TEXTURE =
            ChangedMythic.CMRL("textures/body_morph/pad.png");
    private static ModelPart NORMAL, SLIM;

    private PadsClient() {
    }

    /** 收到 S2C 渲染标记（true=显示 / false=隐藏）。 */
    public static void markPads(UUID playerId, boolean value) {
        RENDER.put(playerId, value);
    }

    public static boolean hasPads(net.minecraft.world.entity.LivingEntity entity) {
        if (!(entity instanceof net.minecraft.client.player.AbstractClientPlayer player)) {
            return false;
        }
        Boolean value = RENDER.get(player.getUUID());
        return value != null && value;
    }

    /**
     * ssc PawPadDeformation#addSurface 几何：掌心 2.1×0.06×1.85 @ z0.775，
     * 三趾 0.75×0.06×1.1 @ z-1.1（x -0.875 + toe×0.87），uv(u+4, v+9)。
     */
    private static LayerDefinition padsLayer(boolean slim) {
        MeshDefinition data = new MeshDefinition();
        for (int i = 0; i < 4; i++) {
            boolean arm = i < 2, left = i % 2 == 0;
            String name = (left ? "left" : "right") + (arm ? "_arm" : "_leg");
            int u = arm ? (left ? 32 : 40) : (left ? 16 : 0);
            int v = left ? 48 : 16;
            float x = arm ? (left ? 1 : -1) * (slim ? 0.5f : 1) : 0;
            // 肉垫根部件挂在肢体行：手臂 y9.999 / 腿 y11.999（与皮肤表面齐平且略高）
            var pads = data.getRoot().addOrReplaceChild(name, CubeListBuilder.create(),
                    PartPose.offset(x, arm ? 9.999f : 11.999f, 0));
            pads.addOrReplaceChild("palm", CubeListBuilder.create().texOffs(u + 4, v + 9)
                            .addBox(-2.1f / 2, 0, -1.85f / 2, 2.1f, 0.06f, 1.85f),
                    PartPose.offset(0, 0, 0.775f));
            for (int toe = 0; toe < 3; toe++) {
                pads.addOrReplaceChild("toe" + toe, CubeListBuilder.create().texOffs(u + 4, v + 9)
                                .addBox(-0.75f / 2, 0, -1.1f / 2, 0.75f, 0.06f, 1.1f),
                        PartPose.offset(-0.875f + toe * 0.87f, 0, -1.1f));
            }
        }
        return LayerDefinition.create(data, 64, 64);
    }

    public static ModelPart pads(boolean slim) {
        if (slim) {
            if (SLIM == null) {
                SLIM = padsLayer(true).bakeRoot();
            }
            return SLIM;
        }
        if (NORMAL == null) {
            NORMAL = padsLayer(false).bakeRoot();
        }
        return NORMAL;
    }
}
