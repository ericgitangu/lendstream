package com.nanolend.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.data.redis.host=localhost",
        "spring.data.redis.port=6379",
        "spring.cloud.gateway.routes[0].id=test-route",
        "spring.cloud.gateway.routes[0].uri=http://localhost:8080",
        "spring.cloud.gateway.routes[0].predicates[0]=Path=/test/**"
})
class ApiGatewayApplicationTests {

    @Test
    void contextLoads() {
    }
}
