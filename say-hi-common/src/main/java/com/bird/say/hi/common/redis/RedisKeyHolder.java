package com.bird.say.hi.common.redis;

/**
 * <p>
 * Redis Key 统一管理类
 * 集中维护所有 Redis key 的格式，避免 key 冲突和硬编码
 * </p>
 *
 * @author Bird
 * @since 2025-01-02
 */
public final class RedisKeyHolder {

    private RedisKeyHolder() {}

    /**
     * Redis Key 格式定义
     * 使用 : 作为分隔符，符合 Redis 规范
     */
    public static final class Keys {
        // 用户相关
        public static final String USER_INFO = "user:info:%s";
        public static final String USER_TOKEN = "user:token:%s";
        public static final String USER_SESSION = "user:session:%s";

        // 消息相关
        public static final String MESSAGE_CACHE = "message:cache:%s";
        public static final String MESSAGE_UNREAD = "message:unread:%s";

        // 聊天相关
        public static final String CHAT_INFO = "chat:info:%s";
        public static final String CHAT_MEMBERS = "chat:members:%s";

        // 锁相关
        public static final String LOCK = "lock:%s:%s";

        // 测试相关
        public static final String TEST = "test:%s";

        private Keys() {}
    }

    /**
     * 格式化 Redis Key
     *
     * @param pattern key 格式模板，如 "user:info:%s"
     * @param args    格式化参数
     * @return 格式化后的 key
     */
    public static String formatKey(String pattern, Object... args) {
        if (args == null || args.length == 0) {
            return pattern;
        }
        return String.format(pattern, args);
    }

    /**
     * 格式化用户信息 Key
     */
    public static String userInfoKey(Object userId) {
        return formatKey(Keys.USER_INFO, userId);
    }

    /**
     * 格式化用户 Token Key
     */
    public static String userTokenKey(Object token) {
        return formatKey(Keys.USER_TOKEN, token);
    }

    /**
     * 格式化分布式锁 Key
     *
     * @param lockType 锁类型
     * @param lockKey  锁的标识
     * @return 锁的 key
     */
    public static String lockKey(String lockType, Object lockKey) {
        return formatKey(Keys.LOCK, lockType, lockKey);
    }

    /**
     * 格式化测试 Key
     */
    public static String testKey(Object... args) {
        return formatKey(Keys.TEST, args);
    }
}
