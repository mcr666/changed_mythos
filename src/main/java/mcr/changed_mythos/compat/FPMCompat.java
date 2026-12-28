package mcr.changed_mythos.compat;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;

import dev.tr7zw.firstperson.api.FirstPersonAPI;
import dev.tr7zw.firstperson.api.PlayerOffsetHandler;

import mcr.changed_mythos.init.ChangedMythicTransfurVariants;

/**
 * FirstPersonModel（FPM）联动桥（软依赖，仅客户端）—— 自 MurmolMod 移植。
 *
 * <p>目标：第一人称显示完整兽身时，通过 FPM 官方 {@link PlayerOffsetHandler}
 * 在世界空间把兽身向后推（远离相机），方向与 FPM 自身的后向偏移
 * 一致（{@code (sin(yaw), 0, -cos(yaw))}），避免模型空间缩放造成的符号歧义。
 *
 * <p>未安装 FPM 时 register() 直接返回，不触碰任何 FPM 类（延迟加载安全）。
 */
public final class FPMCompat {

	private static final String FPM_MODID = "firstperson";

	/** 第一人称下兽身额外后移的格数（scale=1、水平视角基准，实际按体型 scale 缩放） */
	private static final double BACK_OFFSET_BLOCKS = 0.35D;
	/** 视角抬到竖直（90°）时在基础量上线性追加的后移格数 */
	private static final double PITCH_BACK_GAIN = 0.35D;

	private FPMCompat() {
	}

	public static boolean isAvailable() {
		return ModList.get() != null && ModList.get().isLoaded(FPM_MODID);
	}

	/** FPM 正在渲染第一人称玩家身体时为 true（背包界面等自绘玩家模型路径不满足）。 */
	public static boolean isRenderingPlayerFirstPerson() {
		if (!isAvailable()) {
			return false;
		}
		try {
			return FirstPersonAPI.isRenderingPlayer();
		} catch (Throwable t) {
			return false;
		}
	}

	/** 必须在客户端、且确认 {@link #isAvailable()} 后调用。 */
	public static void register() {
		if (isAvailable()) {
			FirstPersonAPI.registerPlayerHandler(new MythosOffsetHandler());
		}
	}

	/**
	 * 变形为本 mod 任一形态时，把第一人称兽身沿 FPM 后向偏移方向再推 0.35 格（随仰角增加），
	 * 位移量随镜像形态实体的渲染缩放链缩放。
	 */
	public static class MythosOffsetHandler implements PlayerOffsetHandler {
		@Override
		public Vec3 applyOffset(AbstractClientPlayer entity, float delta, Vec3 original, Vec3 current) {
			TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariant(entity);
			if (instance == null || !ChangedMythicTransfurVariants.isMythosVariant(instance.getParent()))
				return current;
			// 体型缩放取镜像形态实体的渲染缩放链（BPI 体型 × 形态 mythosScale × SCALE 属性 × alpha），
			// 与渲染器 scaleForBPI/alpha 缩放一致；注意玩家本体的 getScale() 恒为 1（变形渲染的是
			// 镜像实体而非玩家），不能用作体型系数
			double scale = 1.0D;
			ChangedEntity form = instance.getChangedEntity();
			if (form != null) {
				scale = form.getBasicPlayerInfo().getSize(form) * form.getScale();
			}
			float realYaw = Mth.rotLerp(delta, entity.yBodyRotO, entity.yBodyRot);
			double rad = Math.toRadians(realYaw);
			// 仰角越高，额外后移越多：水平（pitch≈0）时 0.35 格刚好离开视角，仰角越大越向后
			double lookUp = Math.max(0.0D, -entity.getXRot()) / 90.0D; // 0=水平，1=竖直向上
			double back = (BACK_OFFSET_BLOCKS + PITCH_BACK_GAIN * lookUp) * scale;
			return current.add(Math.sin(rad) * back, 0.0D, -Math.cos(rad) * back);
		}
	}
}
