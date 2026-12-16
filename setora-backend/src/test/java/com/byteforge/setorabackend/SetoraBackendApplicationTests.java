package com.byteforge.setorabackend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=PostgreSQL",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.jpa.hibernate.ddl-auto=create-drop",
            "spring.flyway.enabled=false",
            "jwt.secret=41EdPKcZnmQ7Ns9m2XOeehfWEEg04Ec+qmpho7t4pPILF2IQTr1IAklcQ/mdvK8k"
        })
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.yaml")
class SetoraBackendApplicationTests {

    @Test
    void contextLoads() {}
}
