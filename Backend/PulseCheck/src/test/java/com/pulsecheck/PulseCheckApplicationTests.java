package com.pulsecheck;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "mongock.enabled=false",
        "pulsecheck.engine.enabled=false"
})
class PulseCheckApplicationTests {

    @Test
    void contextLoads() {
    }
}
