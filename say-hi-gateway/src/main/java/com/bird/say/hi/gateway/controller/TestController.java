package com.bird.say.hi.gateway.controller;

import com.bird.say.hi.common.redis.RedisKeyHolder;
import com.bird.say.hi.common.utils.ProtoUtils;
import com.bird.say.hi.common.utils.RedisLockUtil;
import com.bird.say.hi.im.message.service.MessageService;
import com.bird.say.hi.im.sdk.SendMessageRequest;
import com.bird.say.hi.im.sdk.SendMessageResponse;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.params.SetParams;

/**
 * @author Bird <coder-zrl@qq.com>
 * Created on 2025-10-07
 */
@Slf4j
@RestController
public class TestController {
    @Resource
    private MessageService messageService;

    @Resource
    private Jedis jedis;

    @Resource
    private RedisLockUtil redisLockUtil;

    @GetMapping("/test")
    public String test() {
        return "hello world";
    }

    @GetMapping("/testGrpc")
    public String testGrpc() {
        SendMessageRequest request = SendMessageRequest.newBuilder().setUserId(111).build();
        SendMessageResponse sendMessageResponse = messageService.sendMessage(request);
        return ProtoUtils.oneLine(sendMessageResponse);
    }

    @GetMapping("/testRedis")
    public String testRedis() {
        String key = RedisKeyHolder.testKey("demo");
        jedis.set(key, "hello from jedis");
        return jedis.get(key);
    }

    @GetMapping("/testLock")
    public String testLock() {
        // 使用 RedisKeyHolder 管理锁的 key
        String lockKey = RedisKeyHolder.lockKey("user_register", "user_1");

        // 尝试获取锁（使用 SetParams）
        String result = jedis.set(lockKey, "locked",
                SetParams.setParams().nx().ex(10));

        if ("OK".equals(result)) {
            return "Lock acquired: " + lockKey;
        } else {
            return "Lock failed: " + lockKey;
        }
    }

    /**
     * 测试分布式锁 - 有返回值
     * 访问: http://localhost:10086/testDistributedLock
     */
    @GetMapping("/testDistributedLock")
    public String testDistributedLock() {
        String result = redisLockUtil.supplyWithLock("test_lock", "demo", () -> {
            log.info("获得锁，开始执行业务逻辑");
            // 模拟业务处理
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("业务逻辑执行完成");
            return "分布式锁执行成功！";
        });
        return result;
    }

    /**
     * 测试分布式锁 - 无返回值
     * 访问: http://localhost:10086/testDistributedLockRun
     */
    @GetMapping("/testDistributedLockRun")
    public String testDistributedLockRun() {
        redisLockUtil.runWithLock("test_lock_run", "demo", () -> {
            log.info("无返回值锁 - 开始执行");
            // 模拟业务处理
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("无返回值锁 - 执行完成");
        });
        return "无返回值分布式锁执行完成！";
    }

    /**
     * 测试分布式锁冲突
     * 同时访问两次，第二次会等待重试
     * 访问: http://localhost:10086/testLockConflict
     */
    @GetMapping("/testLockConflict")
    public String testLockConflict() {
        String result = redisLockUtil.supplyWithLock("conflict_test", "resource_1", () -> {
            log.info("持有锁中，模拟长时间业务...");
            // 模拟长时间业务处理（5秒）
            try {
                Thread.sleep(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("长时间业务完成");
            return "业务执行完毕";
        });
        return result;
    }

    /**
     * 手动测试加锁、等待、解锁
     * 访问: http://localhost:10086/testManualLock
     */
    @GetMapping("/testManualLock")
    public String testManualLock() {
        String lockKey = RedisKeyHolder.lockKey("manual_test", "lock_1");
        String lockValue = "manual_lock_value_" + System.currentTimeMillis();

        log.info("========== 开始手动测试锁 ==========");
        log.info("尝试加锁, lockKey={}, lockValue={}", lockKey, lockValue);

        // 1. 加锁
        boolean locked = redisLockUtil.tryLock(lockKey, lockValue, 30);

        if (!locked) {
            log.warn("加锁失败！");
            return "加锁失败，锁已被占用";
        }

        log.info("加锁成功！开始 sleep 5 秒...");

        // 2. 模拟业务处理（sleep 5秒）
        try {
            Thread.sleep(5000);
            log.info("sleep 完成，准备解锁");
        } catch (InterruptedException e) {
            log.error("sleep 被中断", e);
            Thread.currentThread().interrupt();
        }

        // 3. 解锁
        log.info("尝试解锁, lockKey={}, lockValue={}", lockKey, lockValue);
        boolean unlocked = redisLockUtil.unlock(lockKey, lockValue);

        log.info("解锁结果: {}, lockKey={}", unlocked ? "成功" : "失败", lockKey);
        log.info("========== 手动测试锁完成 ==========");

        return String.format("手动锁测试完成 - 加锁: %s, 解锁: %s",
                locked ? "成功" : "失败",
                unlocked ? "成功" : "失败");
    }
}
