package mcr.changed_mythos.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import mcr.changed_mythos.ChangedMythic;
import mcr.changed_mythos.handler.ContainmentHandler;
import mcr.changed_mythos.handler.ContainmentTransit;
import mcr.changed_mythos.handler.TamingCollarHandler;
import mcr.changed_mythos.handler.VowBindings;
import mcr.changed_mythos.handler.VowRestraintHandler;
import mcr.changed_mythos.init.ChangedMythicItems;
import mcr.changed_mythos.item.ReshapeVowItem;
import mcr.changed_mythos.item.RestraintAccessoryItem;
import mcr.changed_mythos.network.VowNetwork;
import net.foxyas.changedaddon.block.ContainmentContainerBlock;
import net.ltxprogrammer.changed.entity.ChangedEntity;
import net.ltxprogrammer.changed.entity.variant.TransfurVariant;
import net.ltxprogrammer.changed.entity.variant.TransfurVariantInstance;
import net.ltxprogrammer.changed.data.AccessorySlotType;
import net.ltxprogrammer.changed.data.AccessorySlots;
import net.ltxprogrammer.changed.process.ProcessTransfur;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * 束缚功能调试指令（权限等级 2）：
 * <ul>
 *   <li>{@code /restraint apply|remove <collar|rein|claws|all> [目标玩家]} —— 施加 / 解除束缚饰品；</li>
 *   <li>{@code /restraint contain <目标> [item|block]} —— 将已兽化玩家或胶兽生物装入其位置新生成的
 *       抑制容器掉落物（默认，永不消失）或方块，收容状态持久；</li>
 *   <li>{@code /restraint vow bind <目标玩家> [坐标]} —— 将目标拴在执行者注视的（或指定坐标的）栏杆上；
 *       {@code /restraint vow release <目标玩家>} —— 解除拴缚；</li>
 *   <li>{@code /restraint uncontain <目标玩家>} —— 解除目标的抑制容器收容
 *       （物品栏持有 / 掉落物或展示框 / 方块三种状态均可），并传送到执行者身边。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = ChangedMythic.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RestraintCommands {
    private static final SuggestionProvider KIND_SUGGESTIONS =
            (ctx, builder) -> suggest(builder, List.of("collar", "rein", "claws", "all"));
    private static final SuggestionProvider MODE_SUGGESTIONS =
            (ctx, builder) -> suggest(builder, List.of("item", "block"));
    /** Changed Addon 抑制容器的 BlockItem 注册名 */
    private static final ResourceLocation CONTAINER_ITEM_ID =
            ResourceLocation.fromNamespaceAndPath("changed_addon", "containment_container");

    @FunctionalInterface
    private interface SuggestionProvider {
        CompletableFuture<Suggestions> getSuggestions(CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder);
    }

    private RestraintCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mythos")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("apply")
                        .then(kindArgument(ctx -> runForTargets(ctx, List.of(ctx.getSource().getPlayerOrException()), true),
                                ctx -> runForTargets(ctx, EntityArgument.getPlayers(ctx, "targets"), true))))
                .then(Commands.literal("remove")
                        .then(kindArgument(ctx -> runForTargets(ctx, List.of(ctx.getSource().getPlayerOrException()), false),
                                ctx -> runForTargets(ctx, EntityArgument.getPlayers(ctx, "targets"), false))))
                .then(Commands.literal("contain")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> contain(ctx, false))
                                .then(Commands.literal("item")
                                        .executes(ctx -> contain(ctx, false)))
                                .then(Commands.literal("block")
                                        .executes(ctx -> contain(ctx, true)))))
                .then(Commands.literal("vow")
                        .then(Commands.literal("bind")
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(ctx -> vowBind(ctx, null))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> vowBind(ctx, BlockPosArgument.getBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("release")
                                .then(Commands.argument("target", EntityArgument.entity())
                                        .executes(RestraintCommands::vowRelease))))
                .then(Commands.literal("uncontain")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(RestraintCommands::uncontain)))
                .then(Commands.literal("paw")
                        .executes(ctx -> togglePads(ctx, List.of(ctx.getSource().getPlayerOrException())))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> togglePads(ctx, EntityArgument.getPlayers(ctx, "targets"))))));
    }

    /** 开关目标玩家的肉垫渲染（默认执行者本人；渲染开合不影响肉垫的减伤 / 击退抗性效果）。 */
    private static int togglePads(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
        for (ServerPlayer target : targets) {
            mcr.changed_mythos.handler.PadsHandler.toggleRender(target);
        }
        return targets.size();
    }

    /** kind 参数：省略 targets 时默认作用于指令执行者本人。 */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> kindArgument(
            com.mojang.brigadier.Command<CommandSourceStack> selfExecutor,
            com.mojang.brigadier.Command<CommandSourceStack> targetsExecutor) {
        return Commands.argument("kind", StringArgumentType.word())
                .suggests(KIND_SUGGESTIONS::getSuggestions)
                .executes(selfExecutor)
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(targetsExecutor));
    }

    private static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, List<String> options) {
        String remaining = builder.getRemainingLowerCase();
        for (String option : options) {
            if (option.startsWith(remaining)) {
                builder.suggest(option);
            }
        }
        return builder.buildFuture();
    }

    // ------------------------------------------------------------------
    // 束缚饰品施加 / 解除
    // ------------------------------------------------------------------

    private static int runForTargets(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets, boolean apply) {
        String kindArg = StringArgumentType.getString(ctx, "kind").toLowerCase(Locale.ROOT);
        List<RestraintAccessoryItem.Kind> kinds = parseKinds(kindArg);
        if (kinds == null) {
            ctx.getSource().sendFailure(Component.translatable("commands.changed_mythos.restraint.unknown_kind", kindArg));
            return 0;
        }
        int count = 0;
        for (ServerPlayer target : targets) {
            for (RestraintAccessoryItem.Kind kind : kinds) {
                count += apply ? equip(ctx.getSource(), target, kind) : unequip(ctx.getSource(), target, kind);
            }
        }
        return count;
    }

    private static List<RestraintAccessoryItem.Kind> parseKinds(String arg) {
        return switch (arg) {
            case "collar" -> List.of(RestraintAccessoryItem.Kind.TAMING_COLLAR);
            case "rein" -> List.of(RestraintAccessoryItem.Kind.BLINDING_REIN);
            case "claws" -> List.of(RestraintAccessoryItem.Kind.CLAW_TIPS);
            case "all" -> List.of(RestraintAccessoryItem.Kind.TAMING_COLLAR,
                    RestraintAccessoryItem.Kind.BLINDING_REIN, RestraintAccessoryItem.Kind.CLAW_TIPS);
            default -> null;
        };
    }

    private static ItemStack stackFor(RestraintAccessoryItem.Kind kind) {
        return switch (kind) {
            case TAMING_COLLAR -> ChangedMythicItems.TAMING_COLLAR.get().getDefaultInstance();
            case BLINDING_REIN -> ChangedMythicItems.BLINDING_REIN.get().getDefaultInstance();
            case CLAW_TIPS -> ChangedMythicItems.NETHERITE_CLAW_TIPS.get().getDefaultInstance();
        };
    }

    /** 为目标穿上束缚饰品；目标形态缺少对应饰品栏位时失败。 */
    private static int equip(CommandSourceStack source, ServerPlayer target, RestraintAccessoryItem.Kind kind) {
        AccessorySlots slots = AccessorySlots.getForEntity(target).orElse(null);
        if (slots == null) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.no_accessories", target.getDisplayName()));
            return 0;
        }
        ItemStack stack = stackFor(kind);
        AccessorySlotType slot = ((RestraintAccessoryItem) stack.getItem()).changedSlot();
        if (!slots.hasSlot(slot) || !slots.isItemAllowedWithOthers(slot, stack)) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.no_slot",
                    target.getDisplayName(), kind.id()));
            return 0;
        }
        // 原有饰品退回目标背包（满则掉落）
        ItemStack displaced = slots.getItem(slot).orElse(ItemStack.EMPTY);
        slots.setItem(slot, stack);
        if (!displaced.isEmpty() && !target.getInventory().add(displaced)) {
            target.drop(displaced, false);
        }
        target.level().playSound(null, target.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.0F);
        source.sendSuccess(() -> Component.translatable("commands.changed_mythos.restraint.applied",
                kind.id(), target.getDisplayName()), true);
        return 1;
    }

    /** 解除目标的束缚饰品并退回其背包（满则掉落）；未穿戴时失败。 */
    private static int unequip(CommandSourceStack source, ServerPlayer target, RestraintAccessoryItem.Kind kind) {
        AccessorySlots slots = AccessorySlots.getForEntity(target).orElse(null);
        if (slots == null) {
            return 0;
        }
        for (AccessorySlotType slot : slots.getSlotTypes().toList()) {
            ItemStack worn = slots.getItem(slot).orElse(ItemStack.EMPTY);
            if (worn.getItem() instanceof RestraintAccessoryItem item && item.getKind() == kind) {
                ItemStack removed = worn.copy();
                if (kind == RestraintAccessoryItem.Kind.TAMING_COLLAR) {
                    TamingCollarHandler.clearControlTag(removed);
                }
                slots.setItem(slot, ItemStack.EMPTY);
                if (!target.getInventory().add(removed)) {
                    target.drop(removed, false);
                }
                target.level().playSound(null, target.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 1.0F, 1.0F);
                source.sendSuccess(() -> Component.translatable("commands.changed_mythos.restraint.removed",
                        kind.id(), target.getDisplayName()), true);
                return 1;
            }
        }
        source.sendFailure(Component.translatable("commands.changed_mythos.restraint.not_worn",
                target.getDisplayName(), kind.id()));
        return 0;
    }

    // ------------------------------------------------------------------
    // 抑制容器收容：把目标装入其位置新生成的掉落物 / 方块
    // ------------------------------------------------------------------

    /** 获取 Changed Addon 的抑制容器 BlockItem；加载异常时返回 null。 */
    private static BlockItem containerBlockItem() {
        return ForgeRegistries.ITEMS.getValue(CONTAINER_ITEM_ID) instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof ContainmentContainerBlock ? blockItem : null;
    }

    private static int contain(CommandContext<CommandSourceStack> ctx, boolean placeBlock)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Entity target = EntityArgument.getEntity(ctx, "target");
        ServerLevel level = source.getLevel();
        BlockItem container = containerBlockItem();
        if (container == null) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.contain_no_container"));
            return 0;
        }
        if (target instanceof ServerPlayer targetPlayer) {
            return containPlayer(source, level, targetPlayer, container, placeBlock);
        }
        if (target instanceof ChangedEntity changed) {
            return containMob(source, level, changed, container, placeBlock);
        }
        source.sendFailure(Component.translatable("commands.changed_mythos.restraint.contain_fail", target.getDisplayName()));
        return 0;
    }

    private static int containPlayer(CommandSourceStack source, ServerLevel level, ServerPlayer target,
            BlockItem container, boolean placeBlock) {
        if (!target.isAlive() || target.isSpectator() || !ProcessTransfur.isPlayerTransfurred(target)
                || ContainmentHandler.isContained(target) || ContainmentHandler.isInTransit(target)) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.contain_fail", target.getDisplayName()));
            return 0;
        }
        TransfurVariantInstance<?> instance = ProcessTransfur.getPlayerTransfurVariant(target);
        TransfurVariant<?> variant = instance == null ? null : instance.getParent();
        if (variant == null) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.contain_fail", target.getDisplayName()));
            return 0;
        }
        // 物品 NBT 与手动收容一致；不再切换旁观者——物品被持有 / 掉落 / 展示的状态由 ContainmentHandler 管理
        ItemStack stack = new ItemStack(container);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putUUID(ContainmentHandler.TAG_CONTAINED_PLAYER, target.getUUID());
        tag.putString(ContainmentHandler.TAG_VARIANT, variant.getFormId().toString());
        tag.putInt(ContainmentHandler.TAG_CONTAINED_GAMEMODE, target.gameMode.getGameModeForPlayer().getId());
        tag.putString(ContainmentHandler.TAG_CONTAINED_NAME, target.getScoreboardName());

        if (target.isPassenger()) {
            target.stopRiding();
        }
        if (target.isSleeping()) {
            target.stopSleeping();
        }
        if (placeBlock) {
            BlockPos pos = target.blockPosition();
            placeContainerBlock(level, pos, container);
            ContainmentHandler.applyCapturedTagToBlock(level, pos, tag);
        } else {
            spawnContainerItem(level, target.position(), stack);
            // 登记转运记录（无时限）：下一 tick 起按掉落物状态固定在远处，被拾起后绑定持有者视角
            ContainmentTransit.get(level.getServer()).start(target.getUUID(),
                    target.gameMode.getGameModeForPlayer().getId(), Long.MAX_VALUE);
        }
        level.playSound(null, target.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 0.8F);
        source.sendSuccess(() -> Component.translatable(placeBlock
                ? "commands.changed_mythos.restraint.contained_block"
                : "commands.changed_mythos.restraint.contained_item", target.getDisplayName()), true);
        return 1;
    }

    private static int containMob(CommandSourceStack source, ServerLevel level, ChangedEntity changed,
            BlockItem container, boolean placeBlock) {
        if (!changed.isAlive()) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.contain_fail", changed.getDisplayName()));
            return 0;
        }
        TransfurVariant<?> variant = changed.getSelfVariant();
        if (variant == null) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.contain_fail", changed.getDisplayName()));
            return 0;
        }
        ItemStack stack = new ItemStack(container);
        CompoundTag tag = stack.getOrCreateTag();
        UUID captureId = UUID.randomUUID();
        tag.putUUID(ContainmentHandler.TAG_CAPTURE_ID, captureId);
        tag.putString(ContainmentHandler.TAG_VARIANT, variant.getFormId().toString());
        tag.putString(ContainmentHandler.TAG_CONTAINED_NAME, changed.getDisplayName().getString());
        changed.discard();
        if (placeBlock) {
            BlockPos pos = changed.blockPosition();
            placeContainerBlock(level, pos, container);
            ContainmentHandler.applyCapturedTagToBlock(level, pos, tag);
        } else {
            spawnContainerItem(level, changed.position(), stack);
            ContainmentTransit.get(level.getServer()).startMob(captureId, variant.getFormId().toString(),
                    level.dimension(), changed.blockPosition(), Long.MAX_VALUE);
        }
        level.playSound(null, changed.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 0.8F);
        source.sendSuccess(() -> Component.translatable(placeBlock
                ? "commands.changed_mythos.restraint.contained_block"
                : "commands.changed_mythos.restraint.contained_item", changed.getDisplayName()), true);
        return 1;
    }

    /** 在目标位置放置抑制容器方块（覆盖原方块，指令场景下强制放置）。 */
    private static void placeContainerBlock(ServerLevel level, BlockPos pos, BlockItem container) {
        BlockState state = container.getBlock().defaultBlockState();
        level.setBlock(pos, state, 3);
    }

    /** 生成收容容器掉落物：设置无限存在时间（防止掉落物消失导致被收容玩家永远困在旁观者模式）与 1 秒拾取延迟。 */
    private static void spawnContainerItem(ServerLevel level, Vec3 pos, ItemStack stack) {
        ItemEntity entity = new ItemEntity(level, pos.x, pos.y + 0.5D, pos.z, stack);
        entity.setUnlimitedLifetime();
        entity.setPickUpDelay(20);
        level.addFreshEntity(entity);
    }

    // ------------------------------------------------------------------
    // 契约之证拴绳控制
    // ------------------------------------------------------------------

    /** 将目标拴在执行者注视的（或指定坐标的）栏杆上。 */
    private static int vowBind(CommandContext<CommandSourceStack> ctx, BlockPos explicitPos)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        ServerLevel fenceLevel = source.getLevel();
        Entity entity = EntityArgument.getEntity(ctx, "target");
        if (!(entity instanceof ServerPlayer target)) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.vow_fail_target", entity.getDisplayName()));
            return 0;
        }
        BlockPos pos = explicitPos;
        if (pos == null) {
            // 未指定坐标：取执行者注视的方块
            HitResult hit = source.getPlayerOrException().pick(8.0D, 1.0F, false);
            if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK
                    || !ReshapeVowItem.isAnchor(fenceLevel.getBlockState(blockHit.getBlockPos()))) {
                source.sendFailure(Component.translatable("commands.changed_mythos.restraint.vow_no_fence"));
                return 0;
            }
            pos = blockHit.getBlockPos();
        }
        BlockPos fencePos = pos; // lambda 内引用需 effectively final
        if (!ReshapeVowItem.isAnchor(fenceLevel.getBlockState(fencePos))) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.vow_no_fence"));
            return 0;
        }
        if (!target.isAlive() || target.isSpectator() || !ProcessTransfur.isPlayerTransfurred(target)) {
            source.sendFailure(Component.translatable("message.changed_mythos.reshape_vow.not_transfurred"));
            return 0;
        }
        VowBindings.get(server).bind(target.getUUID(), fenceLevel.dimension(), fencePos);
        VowRestraintHandler.teleportBesideFence(target, fenceLevel, fencePos);
        VowNetwork.sendBound(target, true);
        VowNetwork.broadcastBindings(server);
        VowRestraintHandler.refreshAnchor(server, fenceLevel.dimension(), fencePos);
        target.level().playSound(null, target.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        source.sendSuccess(() -> Component.translatable("commands.changed_mythos.restraint.vow_bound",
                target.getDisplayName(), fenceLevel.dimension().location().toString(),
                fencePos.getX(), fencePos.getY(), fencePos.getZ()), true);
        return 1;
    }

    /** 解除目标的拴缚。 */
    private static int vowRelease(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        MinecraftServer server = source.getServer();
        Entity entity = EntityArgument.getEntity(ctx, "target");
        if (!(entity instanceof ServerPlayer target)) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.vow_fail_target", entity.getDisplayName()));
            return 0;
        }
        VowBindings data = VowBindings.get(server);
        if (!data.isBound(target.getUUID())) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.vow_not_bound", target.getDisplayName()));
            return 0;
        }
        VowBindings.Binding binding = data.get(target.getUUID());
        data.unbind(target.getUUID());
        VowNetwork.sendBound(target, false);
        VowNetwork.broadcastBindings(server);
        if (binding != null) {
            VowRestraintHandler.refreshAnchor(server, binding.dimension(), binding.pos());
        }
        target.displayClientMessage(Component.translatable("message.changed_mythos.reshape_vow.released"), true);
        target.level().playSound(null, target.blockPosition(), SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
        source.sendSuccess(() -> Component.translatable("commands.changed_mythos.restraint.vow_released",
                target.getDisplayName()), true);
        return 1;
    }

    /** 解除目标玩家的抑制容器收容（物品栏持有 / 掉落物或展示框 / 方块均可），并传送到执行者身边。 */
    private static int uncontain(CommandContext<CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        Entity target = EntityArgument.getEntity(ctx, "target");
        if (!(target instanceof ServerPlayer targetPlayer)) {
            source.sendFailure(Component.translatable("commands.changed_mythos.restraint.uncontain_fail_target",
                    target.getDisplayName()));
            return 0;
        }
        MinecraftServer server = source.getServer();
        ServerPlayer releaser = null;
        try {
            releaser = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ignored) {
            // 控制台执行时无释放者，原地释放
        }
        if (ContainmentHandler.releasePlayer(server, targetPlayer, releaser)) {
            source.sendSuccess(() -> Component.translatable("commands.changed_mythos.restraint.uncontained",
                    targetPlayer.getDisplayName()), true);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.changed_mythos.restraint.not_contained",
                targetPlayer.getDisplayName()));
        return 0;
    }
}
