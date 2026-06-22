package com.careeros;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MongoDBContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    // Singleton containers: started once per JVM, never stopped between test classes.
    // Avoids TestcontainersExtension stopping containers after the first concrete class finishes.
    static final MongoDBContainer MONGO;
    @SuppressWarnings("resource")
    static final GenericContainer<?> REDIS;

    static {
        MONGO = new MongoDBContainer("mongo:7.0");
        REDIS = new GenericContainer<>("redis:7.2").withExposedPorts(6379);
        MONGO.start();
        REDIS.start();
    }

    @DynamicPropertySource
    static void containerProps(DynamicPropertyRegistry r) {
        r.add("spring.data.mongodb.uri", MONGO::getReplicaSetUrl);
        r.add("spring.data.redis.host", REDIS::getHost);
        r.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }
}
