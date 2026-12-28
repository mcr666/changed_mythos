package mcr.changed_mythos.client.screen;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.handler.TamingCollarHandler;
import mcr.changed_mythos.menu.CollaredPlayerMenu;
import net.ltxprogrammer.changed.Changed;
import net.ltxprogrammer.changed.client.gui.AbstractRadialScreen;
import net.ltxprogrammer.changed.entity.PlayerDataExtension;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.util.Color3;
import net.ltxprogrammer.changed.util.SingleRunnable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * 驯服项圈径向控制界面（对齐 Changed Addon 已驯服胶兽的 {@code TamedLatexScreen}）：
 * 使用 Changed 原生径向菜单框架与 goo 段落贴图，选项随查看者身份动态生成：
 * <ul>
 *   <li>项圈状态（展示项，所有查看者可见）；</li>
 *   <li>切换跟随 / 待命（仅项圈主人或无主时可见）；</li>
 *   <li>取下项圈（穿戴者以外均可）。</li>
 * </ul>
 */
public class CollaredPlayerScreen extends AbstractRadialScreen<CollaredPlayerMenu> {
    private static final String PATH_GOO = "textures/gui/radial/goo/";
    private static final String PATH_GOO_SELECTED = "textures/gui/radial/goo_selected/";

    protected final ImmutableList<Interaction> availableInteractions;

    public CollaredPlayerScreen(CollaredPlayerMenu menu, Inventory inventory, Component text) {
        super(menu, inventory, text, getColors(menu.wearer).setForegroundToBright().background(),
                getColors(menu.wearer).setForegroundToBright().foreground(), menu.wearer);

        var builder = ImmutableList.<Interaction>builder();
        // 展示项：项圈状态（不可点击）
        builder.add(new Interaction("view_collar",
                Changed.modResource("textures/gui/tamed_dl_interactions/favor_suit_owner.png"),
                this::viewTooltips, () -> false));
        // 查看背包：打开佩戴者背包只读界面
        builder.add(new Interaction("view_inventory",
                Changed.modResource("textures/gui/tamed_dl_interactions/view_inventory.png"),
                () -> List.of(Component.translatable("gui.changed_mythos.collared_player.inventory")),
                () -> false));
        // 切换跟随 / 待命：仅主人或无主项圈
        if (isOwnerOrUnowned()) {
            builder.add(new Interaction("cycle_follow",
                    Changed.modResource("textures/gui/tamed_dl_interactions/cycle_follow.png"),
                    () -> List.of(
                            Component.translatable("gui.changed_mythos.collared_player.follow"),
                            Component.translatable(isFollowing()
                                    ? "gui.changed_mythos.collared_player.state.follow"
                                    : "gui.changed_mythos.collared_player.state.wander")),
                    () -> false));
            // 切换工作模式（待命 / 钓鱼 / 挖矿）：仅主人
            builder.add(new Interaction("cycle_work",
                    Changed.modResource("textures/gui/tamed_dl_interactions/cycle_target_type.png"),
                    this::workTooltips, () -> false));
        }
        // 取下项圈：穿戴者以外的玩家（界面本身就不会由穿戴者打开）
        builder.add(new Interaction("remove_collar",
                ResourceLocation.tryBuild(ChangedMythic.MODID, "textures/item/taming_collar.png"),
                () -> List.of(
                        Component.translatable("gui.changed_mythos.collared_player.remove"),
                        Component.translatable("gui.changed_mythos.collared_player.remove.desc")),
                () -> false));
        availableInteractions = builder.build();
    }

    /** 穿戴者当前形态的配色（未兽化时回退为白灰）。 */
    public static ColorScheme getColors(@Nullable net.minecraft.world.entity.player.Player wearer) {
        TransfurVariant<?> variant = wearer instanceof PlayerDataExtension extension
                && extension.getTransfurVariant() != null
                ? extension.getTransfurVariant().getParent() : null;
        if (variant == null) {
            return new ColorScheme(Color3.WHITE, Color3.GRAY);
        }
        Pair<Color3, Color3> colors = variant.getColors();
        return new ColorScheme(colors.getFirst(), colors.getSecond());
    }

    private List<Component> viewTooltips() {
        ImmutableList.Builder<Component> tips = ImmutableList.builder();
        tips.add(Component.translatable("gui.changed_mythos.collared_player.view"));
        if (this.menu.wearer != null) {
            tips.add(Component.translatable("gui.changed_mythos.collared_player.wearer",
                    this.menu.wearer.getDisplayName()));
        }
        var tag = collarTag();
        if (tag != null && tag.hasUUID(TamingCollarHandler.TAG_OWNER)) {
            tips.add(Component.translatable("gui.changed_mythos.collared_player.owner", ownerName(tag)));
        } else {
            tips.add(Component.translatable("gui.changed_mythos.collared_player.no_owner"));
        }
        tips.add(Component.translatable(isFollowing()
                ? "gui.changed_mythos.collared_player.state.follow"
                : "gui.changed_mythos.collared_player.state.wander"));
        return tips.build();
    }

    @Nullable
    private CompoundTag collarTag() {
        return this.menu.wearer != null ? TamingCollarHandler.getWornCollar(this.menu.wearer).getTag() : null;
    }

    private boolean isOwnerOrUnowned() {
        var tag = collarTag();
        return tag == null || !tag.hasUUID(TamingCollarHandler.TAG_OWNER)
                || tag.getUUID(TamingCollarHandler.TAG_OWNER).equals(this.menu.player.getUUID());
    }

    private boolean isFollowing() {
        var tag = collarTag();
        return tag != null && tag.getBoolean(TamingCollarHandler.TAG_FOLLOWING);
    }

    /** 工作模式提示：当前模式与各模式含义。 */
    private List<Component> workTooltips() {
        int mode = this.menu.wearer != null ? TamingCollarHandler.getWorkMode(this.menu.wearer)
                : TamingCollarHandler.WORK_NONE;
        String key = mode == TamingCollarHandler.WORK_FISHING ? "fishing"
                : mode == TamingCollarHandler.WORK_MINING ? "mining" : "none";
        return List.of(
                Component.translatable("gui.changed_mythos.collared_player.work"),
                Component.translatable("gui.changed_mythos.collared_player.work.current",
                        Component.translatable("gui.changed_mythos.collared_player.work." + key)));
    }

    private String ownerName(CompoundTag tag) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        var owner = server != null ? server.getPlayerList().getPlayer(tag.getUUID(TamingCollarHandler.TAG_OWNER)) : null;
        return owner != null ? owner.getScoreboardName() : tag.getUUID(TamingCollarHandler.TAG_OWNER).toString();
    }

    protected ResourceLocation getTextureForSection(int section, boolean thisHovered, boolean anyHovered, boolean active) {
        return Changed.modResource(((thisHovered || (!anyHovered && active)) ? PATH_GOO_SELECTED : PATH_GOO) + section + ".png");
    }

    @Override
    public int getCount() {
        return availableInteractions.size();
    }

    @Override
    public @Nullable List<Component> tooltipsFor(int section) {
        return interactionSafe(section).tooltips().get();
    }

    /** 条目安全访问：径向框架的背景 goo 圈固定渲染 8 个扇区，超出条目数的扇区复用最后一个条目的属性。 */
    private Interaction interactionSafe(int section) {
        if (availableInteractions.isEmpty()) {
            return new Interaction("view_collar", Changed.modResource("textures/gui/tamed_dl_interactions/view_inventory.png"),
                    () -> List.of(), () -> false);
        }
        return availableInteractions.get(Math.min(Math.max(section, 0), availableInteractions.size() - 1));
    }

    @Override
    public void renderSectionBackground(GuiGraphics graphics, int section, double x, double y, float partialTicks, int mouseX, int mouseY, float red, float green, float blue) {
        var hovered = getSectionAt(mouseX, mouseY);
        boolean anyHovered = hovered.isPresent();
        boolean thisHovered = anyHovered && hovered.get() == section;
        graphics.setColor(red, green, blue, 1);
        graphics.blit(getTextureForSection(section, thisHovered, anyHovered,
                        interactionSafe(section).shouldHighlight().get()),
                (int) x - 32 + this.leftPos, (int) y - 32 + this.topPos, 0, 0, 64, 64, 64, 64);
    }

    @Override
    public void renderSectionForeground(GuiGraphics graphics, int section, double x, double y, float partialTicks, int mouseX, int mouseY, float red, float green, float blue, float alpha) {
        ResourceLocation texture = interactionSafe(section).texture();
        boolean itemIcon = texture.getNamespace().equals(ChangedMythic.MODID);
        // 物品图标为 16x16，按整图放大绘制；交互图标为 48x48 帧贴图
        int texSize = itemIcon ? 16 : 48;
        graphics.setColor(0, 0, 0, 0.5f);
        graphics.blit(texture, (int) x - 24 + this.leftPos + 3, (int) y - 24 + this.topPos + 3,
                0, 0, 48, 48, texSize, texSize);
        graphics.setColor(red, green, blue, 1);
        graphics.blit(texture, (int) x - 24 + this.leftPos, (int) y - 24 + this.topPos,
                0, 0, 48, 48, texSize, texSize);
    }

    @Override
    public boolean handleClicked(int section, SingleRunnable close) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        Interaction interaction = interactionSafe(section);
        if (!interaction.command().equals("view_collar")) {            var tag = new CompoundTag();
            tag.putString("command", interaction.command());
            getMenu().setDirty(tag);
        }
        return false;
    }

    public record Interaction(String command, ResourceLocation texture,
                              Supplier<List<Component>> tooltips, Supplier<Boolean> shouldHighlight) {
    }
}
