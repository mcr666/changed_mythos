package mcr.changed_mythos.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Optional;

/**
 * SSC-Extras {@code RiggedMesh} 的最小移植（Forge/Mojmap）：解析 body_morph 网格 JSON
 * （{@code textures} 列表 + {@code bones} 数组，part 顶点为每顶点 8 个 float——
 * x,y,z,u,v,nx,ny,nz，四顶点一四边形，共 32 float/quad），仅取指定骨骼的首个 part
 * 供爪尖渲染使用；{@link #emit} 按当前 PoseStack 变换逐顶点写入 VertexConsumer。
 */
public final class BodyMesh {
    private final float[] vertices;

    private BodyMesh(float[] vertices) {
        this.vertices = vertices;
    }

    public static BodyMesh load(ResourceLocation source, ResourceLocation textureDirectory) {
        try {
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(source);
            if (resource.isEmpty()) {
                throw new IllegalStateException("Missing body mesh: " + source);
            }
            JsonObject data;
            try (InputStream stream = resource.get().open(); InputStreamReader reader = new InputStreamReader(stream)) {
                data = JsonParser.parseReader(reader).getAsJsonObject();
            }
            String textureName = data.getAsJsonArray("textures").get(0).getAsString();
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(
                    textureDirectory.getNamespace(), textureDirectory.getPath() + textureName);
            TEXTURE = texture;
            for (var boneValue : data.getAsJsonArray("bones")) {
                JsonObject bone = boneValue.getAsJsonObject();
                if (!"claw".equals(bone.get("name").getAsString())) {
                    continue;
                }
                JsonObject part = bone.getAsJsonArray("parts").get(0).getAsJsonObject();
                var array = part.getAsJsonArray("vertices");
                float[] vertices = new float[array.size()];
                for (int i = 0; i < vertices.length; i++) {
                    vertices[i] = array.get(i).getAsFloat();
                }
                return new BodyMesh(vertices);
            }
            throw new IllegalStateException("Body mesh has no 'claw' bone: " + source);
        } catch (Exception error) {
            throw new IllegalStateException("Cannot load body mesh " + source, error);
        }
    }

    /** 网格使用的贴图（load 时写入）。 */
    public static ResourceLocation TEXTURE;

    public ResourceLocation texture() {
        return TEXTURE;
    }

    /** 按 PoseStack 变换逐顶点绘制（四顶点四边形直写，法线随姿态矩阵变换）。 */
    public void emit(PoseStack ps, VertexConsumer consumer, int light) {
        Matrix4f position = ps.last().pose();
        Matrix3f normal = ps.last().normal();
        float[] v = vertices;
        for (int i = 0; i < v.length; i += 8) {
            consumer.vertex(position, v[i], v[i + 1], v[i + 2])
                    .color(1.0F, 1.0F, 1.0F, 1.0F)
                    .uv(v[i + 3], v[i + 4])
                    .overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .uv2(light)
                    .normal(normal, v[i + 5], v[i + 6], v[i + 7])
                    .endVertex();
        }
    }
}
