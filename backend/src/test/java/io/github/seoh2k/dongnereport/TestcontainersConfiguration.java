package io.github.seoh2k.dongnereport;

import java.nio.file.Path;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * 테스트마다 개발 DB와 분리된 임시 PostGIS DB를 띄운다.
 * 개발용 compose.yaml과 같은 Dockerfile로 이미지를 만들어, 두 환경의 DB 버전을 맞춘다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final Path POSTGIS_DOCKERFILE = Path.of("docker/postgis/Dockerfile");

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        String imageName = new ImageFromDockerfile("dongne-postgis-test", false)
                .withDockerfile(POSTGIS_DOCKERFILE)
                .get();
        return new PostgreSQLContainer(
                DockerImageName.parse(imageName).asCompatibleSubstituteFor("postgres"));
    }
}
