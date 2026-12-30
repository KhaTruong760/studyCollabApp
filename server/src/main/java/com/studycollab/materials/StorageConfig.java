package com.studycollab.materials;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Sets up access to S3, or to LocalStack during development. */
@Configuration
public class StorageConfig {

	/** Signs upload links. It only does calculations, and never connects to S3 itself. */
	@Bean
	public S3Presigner s3Presigner(
			@Value("${app.aws.region}") String region,
			@Value("${app.aws.public-endpoint}") String publicEndpoint) {
		S3Presigner.Builder builder = S3Presigner.builder().region(Region.of(region));

		boolean usesLocalStack = !publicEndpoint.isBlank();
		if (usesLocalStack) {
			builder.endpointOverride(URI.create(publicEndpoint));
			// Puts the bucket name in the path (localhost:4566/bucket) instead of the host name (bucket.localhost:4566).
			builder.serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
			// LocalStack accepts any credentials, but the SDK refuses to sign without some.
			builder.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")));
		} else {
			// In AWS, uses the permissions of the ECS task.
			builder.credentialsProvider(DefaultCredentialsProvider.builder().build());
		}

		return builder.build();
	}

}
