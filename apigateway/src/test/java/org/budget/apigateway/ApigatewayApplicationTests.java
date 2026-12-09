package org.budget.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "jwt.secret=gateway-test-secret-key-0123456789abcdef")
class ApigatewayApplicationTests {

    @Test
    void contextLoads() {
    }

}
