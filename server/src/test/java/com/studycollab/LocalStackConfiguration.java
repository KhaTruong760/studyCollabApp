package com.studycollab;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts LocalStack for tests that need S3. Kept apart from {@link TestcontainersConfiguration},
 * so tests that don't need S3 don't have to wait for it.
 */
@TestConfiguration(proxyBeanMethods = false)
public class LocalStackConfiguration {

	private static final int LOCALSTACK_PORT = 4566;

	@Bean
	GenericContainer<?> localStackContainer() {
		// Same image as docker-compose.yml.
		return new GenericContainer<>(DockerImageName.parse("localstack/localstack:4.12"))
				.withEnv("SERVICES", "s3")
				.withExposedPorts(LOCALSTACK_PORT)
				.waitingFor(Wait.forHttp("/_localstack/health").forPort(LOCALSTACK_PORT));
	}

	/** Points the app at the container, which gets a random port every time. */
	@Bean
	DynamicPropertyRegistrar localStackProperties(GenericContainer<?> localStackContainer) {
		String endpoint = "http://" + localStackContainer.getHost() + ":" + localStackContainer.getMappedPort(LOCALSTACK_PORT);
		return registry -> {
			registry.add("app.aws.endpoint", () -> endpoint);
			registry.add("app.aws.public-endpoint", () -> endpoint);
		};
	}

}
