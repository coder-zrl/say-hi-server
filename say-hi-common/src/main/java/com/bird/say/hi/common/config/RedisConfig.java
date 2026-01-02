package com.bird.say.hi.common.config;

import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;

/**
 * Redis 配置类
 *
 * @author Bird <coder-zrl@qq.com>
 * Created on 2025-01-02
 */
@Configuration
public class RedisConfig {

    @Bean
    public JedisPool jedisPool(RedisProperties redisProperties) {
        JedisPoolConfig poolConfig = new JedisPoolConfig();
        // 禁用 JMX 避免 MBean 注册冲突
        poolConfig.setJmxEnabled(false);

        RedisProperties.Pool pool = redisProperties.getLettuce().getPool();

        if (pool != null) {
            poolConfig.setMaxTotal(pool.getMaxActive());
            poolConfig.setMaxIdle(pool.getMaxIdle());
            poolConfig.setMinIdle(pool.getMinIdle());
            if (pool.getMaxWait() != null) {
                poolConfig.setMaxWait(pool.getMaxWait());
            }
        }

        return new JedisPool(poolConfig,
                redisProperties.getHost(),
                redisProperties.getPort(),
                (int) redisProperties.getTimeout().toMillis(),
                redisProperties.getPassword());
    }

    // Jedis Bean 以兼容现有代码
    // 注意：单例 Jedis 不是线程安全的，仅供测试使用
    // 生产环境建议注入 JedisPool 或使用 RedisTemplate
    @Bean(destroyMethod = "close")
    public Jedis jedis(JedisPool jedisPool) {
        return jedisPool.getResource();
    }
}
