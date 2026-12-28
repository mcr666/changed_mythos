package mcr.changed_mythos.init;

import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.block.BanzaBlock;
import mcr.changed_mythos.block.ReshapeVowBlock;
import mcr.changed_mythos.block.YaogaoMirrorBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * 方块注册：照妖镜方块（移植自 MurmolMod 的 TruthMirrorBlock，由照妖镜物品潜行右键贴面放置；
 * 无方块物品，破坏后掉落照妖镜物品）。右键打开形态信物合成界面。
 */
public class ChangedMythicBlocks {
    public static final DeferredRegister<Block> REGISTRY =
            DeferredRegister.create(ForgeRegistries.BLOCKS, ChangedMythic.MODID);

    public static final RegistryObject<Block> YAOGAO_MIRROR =
            REGISTRY.register("yaogao_mirror", () -> new YaogaoMirrorBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(0.3F)
                            .sound(SoundType.AMETHYST)
                            .noOcclusion()
                            .forceSolidOn()
                            .isSuffocating((state, level, pos) -> false)
                            .isViewBlocking((state, level, pos) -> false)));

    /** 磐座（自 MurmolMod 的 BanzaBlock）：狛犬右键可吸附并立即进入磐座石像状态。 */
    public static final RegistryObject<Block> BANZA =
            REGISTRY.register("banza", () -> new BanzaBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.STONE)
                            .strength(2.0F, 6.0F)
                            .sound(SoundType.DEEPSLATE)));

    /** 契约之证方块：硬度和石头一致；不加入任何挖掘标签，任何工具都无法加速挖掘。
     *  由契约之证物品潜行右键放置（无方块物品、无掉落物），玩家或生物触碰即被拴在其方块中心；
     *  有拴缚锚点指向时进入激活态（水平四面切换为兽首浮雕贴图）。 */
    public static final RegistryObject<Block> RESHAPE_VOW_BLOCK =
            REGISTRY.register("reshape_vow_block", () -> new ReshapeVowBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_RED)
                            .strength(1.5F, 6.0F)
                            .sound(SoundType.STONE)
                            .noLootTable()));
}
