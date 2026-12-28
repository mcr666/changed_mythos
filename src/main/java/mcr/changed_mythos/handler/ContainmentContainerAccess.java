package mcr.changed_mythos.handler;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 抑制容器方块实体扩展接口（由 {@code ContainmentContainerBlockEntityMixin} 实现）：
 * 记录被收容在容器内的玩家 UUID 与其被装入前的游戏模式。
 */
public interface ContainmentContainerAccess {
    @Nullable
    UUID getContainedPlayer();

    void setContainedPlayer(@Nullable UUID playerId);

    /** 被收容玩家装入前的游戏模式 id（{@code GameType.getId()}），-1 表示未记录。 */
    int getContainedGameMode();

    void setContainedGameMode(int gameMode);
}
