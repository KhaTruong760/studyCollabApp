package com.studycollab.materials;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/** Where uploaded files live in S3, and how browsers get permission to put them there. */
@Component
public class MaterialStorage {

	/** How long an upload link works. S3 only checks this when the upload starts. */
	public static final Duration UPLOAD_LINK_LIFETIME = Duration.ofMinutes(10);

	private final S3Presigner s3Presigner;
	private final String bucket;

	public MaterialStorage(S3Presigner s3Presigner, @Value("${app.aws.materials-bucket}") String bucket) {
		this.s3Presigner = s3Presigner;
		this.bucket = bucket;
	}

	/**
	 * The file's place in the bucket. The room is part of it, so an upload made for one room
	 * can't be added to another.
	 */
	public static String buildStorageKey(UUID roomId, UUID uploadId) {
		return "rooms/" + roomId + "/uploads/" + uploadId;
	}

	/**
	 * Signs a link that lets a browser upload one file straight to S3.
	 *
	 * The type, size and checksum are part of the signature, so S3 refuses any other file.
	 */
	public UploadLink createUploadLink(String storageKey, String contentType, long sizeBytes, String checksumSha256) {
		// We write checksums as hex, but S3 expects base64.
		byte[] checksumBytes = HexFormat.of().parseHex(checksumSha256);
		String checksumBase64 = Base64.getEncoder().encodeToString(checksumBytes);

		PutObjectRequest putObjectRequest = PutObjectRequest.builder()
				.bucket(bucket)
				.key(storageKey)
				.contentType(contentType)
				.contentLength(sizeBytes)
				.checksumSHA256(checksumBase64)
				.build();
		PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
				.signatureDuration(UPLOAD_LINK_LIFETIME)
				.putObjectRequest(putObjectRequest)
				.build();
		PresignedPutObjectRequest presignedRequest = s3Presigner.presignPutObject(presignRequest);

		Map<String, String> headersToSend = findHeadersToSend(presignedRequest.signedHeaders());
		return new UploadLink(presignedRequest.url().toString(), headersToSend, presignedRequest.expiration());
	}

	/** The signed headers the web app must set itself. Browsers fill in the other two and don't let a page set them. */
	private static Map<String, String> findHeadersToSend(Map<String, List<String>> signedHeaders) {
		Map<String, String> headersToSend = new HashMap<>();
		for (Map.Entry<String, List<String>> header : signedHeaders.entrySet()) {
			String headerName = header.getKey();
			boolean isSetByBrowser = headerName.equalsIgnoreCase("host") || headerName.equalsIgnoreCase("content-length");
			if (!isSetByBrowser) {
				headersToSend.put(headerName, header.getValue().get(0));
			}
		}
		return headersToSend;
	}

	/** A signed link, and the headers that must be sent along with the file. */
	public record UploadLink(String url, Map<String, String> headers, Instant expiresAt) {
	}

}
