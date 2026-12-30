package com.studycollab.materials;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ChecksumMode;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/** Where uploaded files live in S3, how browsers get permission to put them there, and what has arrived. */
@Component
public class MaterialStorage {

	/** How long an upload link works. S3 only checks this when the upload starts. */
	public static final Duration UPLOAD_LINK_LIFETIME = Duration.ofMinutes(10);

	/**
	 * How long a download link works. Longer than for uploads, because pdf.js may fetch a large file
	 * in parts while someone reads. Someone removed from the room can use their last link until it expires.
	 */
	public static final Duration DOWNLOAD_LINK_LIFETIME = Duration.ofHours(1);

	private final S3Client s3Client;
	private final S3Presigner s3Presigner;
	private final String bucket;

	public MaterialStorage(
			S3Client s3Client,
			S3Presigner s3Presigner,
			@Value("${app.aws.materials-bucket}") String bucket) {
		this.s3Client = s3Client;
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

	/** Signs a link that lets a browser download one file straight from S3. */
	public SignedDownload createDownloadLink(String storageKey) {
		GetObjectRequest getObjectRequest = GetObjectRequest.builder()
				.bucket(bucket)
				.key(storageKey)
				.build();
		GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
				.signatureDuration(DOWNLOAD_LINK_LIFETIME)
				.getObjectRequest(getObjectRequest)
				.build();
		PresignedGetObjectRequest presignedRequest = s3Presigner.presignGetObject(presignRequest);

		return new SignedDownload(presignedRequest.url().toString(), presignedRequest.expiration());
	}

	/** Asks S3 about an uploaded file, without downloading it. Empty if there is no file with this key. */
	public Optional<StoredFile> findFile(String storageKey) {
		HeadObjectRequest request = HeadObjectRequest.builder()
				.bucket(bucket)
				.key(storageKey)
				// Without this, S3 leaves the checksum out of its answer.
				.checksumMode(ChecksumMode.ENABLED)
				.build();

		HeadObjectResponse response;
		try {
			response = s3Client.headObject(request);
		} catch (NoSuchKeyException exception) {
			return Optional.empty();
		}

		// S3 answers with base64, but we write checksums as hex.
		String checksumSha256 = null;
		if (response.checksumSHA256() != null) {
			byte[] checksumBytes = Base64.getDecoder().decode(response.checksumSHA256());
			checksumSha256 = HexFormat.of().formatHex(checksumBytes);
		}
		return Optional.of(new StoredFile(response.contentType(), response.contentLength(), checksumSha256));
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

	/** What S3 knows about an uploaded file. The checksum is hex, or null if the file was uploaded without one. */
	public record StoredFile(String contentType, Long sizeBytes, String checksumSha256) {
	}

	public record SignedDownload(String url, Instant expiresAt) {
	}

	/** A signed link, and the headers that must be sent along with the file. */
	public record UploadLink(String url, Map<String, String> headers, Instant expiresAt) {
	}

}
