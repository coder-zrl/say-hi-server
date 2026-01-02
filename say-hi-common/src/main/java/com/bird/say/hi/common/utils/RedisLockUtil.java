package com.bird.say.hi.common.utils;

import com.bird.say.hi.common.redis.RedisKeyHolder;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.params.SetParams;

import java.net.InetAddress;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Redis 分布式锁工具类
 *
 * @author Bird <coder-zrl@qq.com>
 * Created on 2025-01-02
 */
@Slf4j
@Component
public class RedisLockUtil {

    @Resource
    private JedisPool jedisPool;

    /**
     * 默认锁过期时间（秒）
     */
    private static final int DEFAULT_LOCK_TTL_SECONDS = 30;

    /**
     * 默认重试间隔（毫秒）
     */
    private static final int DEFAULT_RETRY_INTERVAL_MS = 100;

    /**
     * 默认最大重试次数
     */
    private static final int DEFAULT_MAX_RETRY_TIMES = 10;

    /**
     * 安全解锁的 Lua 脚本
     * 只有当锁的值与期望值匹配时才删除，避免误删其他人的锁
     */
    private static final String UNLOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                    "return redis.call('del', KEYS[1]) " +
                    "else " +
                    "return 0 " +
                    "end";

    /**
     * 尝试获取锁
     *
     * @param lockKey    锁的 key
     * @param lockValue 锁的值（通常是唯一标识，用于解锁时验证）
     * @param ttlSeconds 锁的过期时间（秒）
     * @return 是否成功获取锁
     */
    public boolean tryLock(String lockKey, String lockValue, int ttlSeconds) {
        try (Jedis jedis = jedisPool.getResource()) {
            SetParams params = SetParams.setParams().nx().ex(ttlSeconds);
            String result = jedis.set(lockKey, lockValue, params);
            return "OK".equals(result);
        } catch (Exception e) {
            log.error("[RedisLockUtil] tryLock error, lockKey: {}", lockKey, e);
            return false;
        }
    }

    /**
     * 尝试获取锁（使用默认过期时间）
     *
     * @param lockKey    锁的 key
     * @param lockValue 锁的值
     * @return 是否成功获取锁
     */
    public boolean tryLock(String lockKey, String lockValue) {
        return tryLock(lockKey, lockValue, DEFAULT_LOCK_TTL_SECONDS);
    }

    /**
     * 尝试获取锁（带重试）
     *
     * @param lockKey         锁的 key
     * @param lockValue       锁的值
     * @param ttlSeconds      锁的过期时间（秒）
     * @param maxRetryTimes   最大重试次数
     * @param retryIntervalMs 重试间隔（毫秒）
     * @return 是否成功获取锁
     */
    public boolean tryLockWithRetry(String lockKey, String lockValue, int ttlSeconds,
                                     int maxRetryTimes, int retryIntervalMs) {
        int tryTimes = 0;
        boolean hasConflict = false;

        while (tryTimes < maxRetryTimes) {
            tryTimes++;
            boolean locked = tryLock(lockKey, lockValue, ttlSeconds);

            if (locked) {
                if (hasConflict) {
                    log.debug("[RedisLockUtil] got lock after retry, tryTimes: {}, lockKey: {}, lockValue: {}",
                            tryTimes, lockKey, lockValue);
                }
                return true;
            }

            hasConflict = true;
            String currentLockValue = getLockInfo(lockKey);

            if (tryTimes >= maxRetryTimes) {
                log.warn("[RedisLockUtil] failed to get lock after {} retries, lockKey: {}, currentLockValue: {}",
                        tryTimes, lockKey, currentLockValue);
                return false;
            }

            log.debug("[RedisLockUtil] lock conflict, tryTimes: {}, lockKey: {}, currentLockValue: {}",
                    tryTimes, lockKey, currentLockValue);

            // 等待后重试
            sleepUninterruptibly(retryIntervalMs);
        }

        return false;
    }

    /**
     * 尝试获取锁（带重试，使用默认配置）
     *
     * @param lockKey    锁的 key
     * @param lockValue 锁的值
     * @return 是否成功获取锁
     */
    public boolean tryLockWithRetry(String lockKey, String lockValue) {
        return tryLockWithRetry(lockKey, lockValue, DEFAULT_LOCK_TTL_SECONDS,
                DEFAULT_MAX_RETRY_TIMES, DEFAULT_RETRY_INTERVAL_MS);
    }

    /**
     * 安全解锁（使用 Lua 脚本确保原子性）
     *
     * @param lockKey    锁的 key
     * @param lockValue 锁的值（必须与加锁时的值一致才能解锁）
     * @return 是否成功解锁
     */
    public boolean unlock(String lockKey, String lockValue) {
        try (Jedis jedis = jedisPool.getResource()) {
            Object result = jedis.eval(UNLOCK_SCRIPT,
                    Collections.singletonList(lockKey),
                    Collections.singletonList(lockValue));
            return Long.valueOf(1).equals(result);
        } catch (Exception e) {
            log.error("[RedisLockUtil] unlock error, lockKey: {}", lockKey, e);
            return false;
        }
    }

    /**
     * 获取锁的持有者信息
     *
     * @param lockKey 锁的 key
     * @return 锁的值（如果锁存在）
     */
    public String getLockInfo(String lockKey) {
        try (Jedis jedis = jedisPool.getResource()) {
            return jedis.get(lockKey);
        } catch (Exception e) {
            log.error("[RedisLockUtil] getLockInfo error, lockKey: {}", lockKey, e);
            return null;
        }
    }

    /**
     * 执行带锁的操作（自动生成唯一 lockValue）
     *
     * @param lockType    锁类型（如 "user_register"）
     * @param lockId      锁标识（如 "user_123"）
     * @param supplier    要执行的操作
     * @param <T>         返回值类型
     * @return 操作的返回值
     */
    public <T> T supplyWithLock(String lockType, String lockId, Supplier<T> supplier) {
        String lockKey = RedisKeyHolder.lockKey(lockType, lockId);
        String lockValue = generateLockValue();
        return supplyWithLockDirect(lockKey, lockValue, supplier);
    }

    /**
     * 执行带锁的操作（使用指定的 lockKey，使用默认配置）
     *
     * @param lockKey    锁的 key
     * @param lockValue  锁的值
     * @param supplier   要执行的操作
     * @param <T>        返回值类型
     * @return 操作的返回值
     */
    public <T> T supplyWithLockDirect(String lockKey, String lockValue, Supplier<T> supplier) {
        return supplyWithLock(lockKey, lockValue, DEFAULT_LOCK_TTL_SECONDS,
                DEFAULT_MAX_RETRY_TIMES, DEFAULT_RETRY_INTERVAL_MS, supplier);
    }

    /**
     * 执行带锁的操作（完整参数）
     *
     * @param lockKey         锁的 key
     * @param lockValue       锁的值
     * @param ttlSeconds      锁的过期时间（秒）
     * @param maxRetryTimes   最大重试次数
     * @param retryIntervalMs 重试间隔（毫秒）
     * @param supplier        要执行的操作
     * @param <T>             返回值类型
     * @return 操作的返回值
     */
    public <T> T supplyWithLock(String lockKey, String lockValue, int ttlSeconds,
                                 int maxRetryTimes, int retryIntervalMs, Supplier<T> supplier) {
        log.debug("[RedisLockUtil] start to get lock, lockKey: {}, lockValue: {}", lockKey, lockValue);

        boolean locked = false;
        long startTime = System.currentTimeMillis();

        try {
            // 尝试加锁
            locked = tryLockWithRetry(lockKey, lockValue, ttlSeconds, maxRetryTimes, retryIntervalMs);

            if (!locked) {
                log.error("[RedisLockUtil] failed to get lock, lockKey: {}, lockValue: {}", lockKey, lockValue);
                throw new RuntimeException("Failed to acquire lock: " + lockKey);
            }

            log.debug("[RedisLockUtil] got lock successfully, lockKey: {}, lockValue: {}", lockKey, lockValue);

            // 执行业务逻辑
            return supplier.get();

        } finally {
            long timeCost = System.currentTimeMillis() - startTime;

            // 安全解锁：只有当锁还未过期且是我们持有的锁时才解锁
            // 避免误删其他人的锁
            if (locked) {
                // 如果执行时间接近锁的过期时间，不主动解锁，避免误删其他人的锁
                long unlockTtlMs = (ttlSeconds - 1) * 1000L; // 提前1秒不解锁
                if (timeCost < unlockTtlMs) {
                    boolean unlocked = unlock(lockKey, lockValue);
                    if (!unlocked) {
                        log.warn("[RedisLockUtil] failed to unlock or lock already expired, lockKey: {}, lockValue: {}",
                                lockKey, lockValue);
                    }
                } else {
                    log.warn("[RedisLockUtil] skip unlock due to long execution time, timeCost: {}ms, ttl: {}s, lockKey: {}",
                            timeCost, ttlSeconds, lockKey);
                }
            }
        }
    }

    /**
     * 执行带锁的操作（无返回值）
     *
     * @param lockType 锁类型
     * @param lockId   锁标识
     * @param runnable 要执行的操作
     */
    public void runWithLock(String lockType, String lockId, Runnable runnable) {
        supplyWithLock(lockType, lockId, () -> {
            runnable.run();
            return null;
        });
    }

    /**
     * 生成唯一的锁值
     *
     * @return 唯一的锁值（包含机器标识、线程标识、UUID、时间戳）
     */
    private String generateLockValue() {
        return String.format("%s:%s:%s:%d",
                getHostName(),
                Thread.currentThread().getName(),
                UUID.randomUUID(),
                System.currentTimeMillis());
    }

    /**
     * 获取主机名
     */
    private String getHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            return "unknown";
        }
    }

    /**
     * 不可中断的睡眠
     */
    private void sleepUninterruptibly(long millis) {
        try {
            TimeUnit.MILLISECONDS.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
