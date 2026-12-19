package com.ticketbooking.seatservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

@Configuration
public class RedisLockConfig {

    @Bean
    public RedisScript<String> seatLockScript() {
        String script = """
                local userId = ARGV[1]
                local ttl = ARGV[2]
                local acquired = {}
                for i, key in ipairs(KEYS) do
                    if redis.call('SET', key, userId, 'NX', 'EX', ttl) then
                        table.insert(acquired, key)
                    else
                        for j, acquiredKey in ipairs(acquired) do
                            redis.call('DEL', acquiredKey)
                        end
                        return 'FAIL'
                    end
                end
                return 'OK'
                """;
        DefaultRedisScript<String> redisScript = new DefaultRedisScript<>();
        redisScript.setScriptText(script);
        redisScript.setResultType(String.class);
        return redisScript;
    }
}
