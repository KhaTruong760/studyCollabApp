package com.studycollab.materials;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Sets up access to S3, or to LocalStack during development. */
@Configuration
public class StorageConfig {

	/** Connects to S3 from the server, for example to check that an upload arrived. */
	@Bean
	public S3Client s3Client(
			@Value("${app.aws.region}") String region,
			@Value("${app.aws.endpoint}") String endpoint) {
		S3ClientBuilder builder = S3Client.builder().region(Region.of(region));

		boolean usesLocalStack = !endpoint.isBlank();
		if (usesLocalStack) {
			builder.endpointOverride(URI.create(endpoint));
			builder.forcePathStyle(true);
		}
		builder.credentialsProvider(chooseCredentials(usesLocalStack));

		return builder.build();
	}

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
		}
		builder.credentialsProvider(chooseCredentials(usesLocalStack));

		return builder.build();
	}

	private static AwsCredentialsProvider chooseCredentials(boolean usesLocalStack) {
		if (usesLocalStack) {
			// LocalStack accepts any credentials, but the SDK refuses to sign without some.
			return StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
		}
		// In AWS, uses the permissions of the ECS task.
		return DefaultCredentialsProvider.builder().build();
	}

}
