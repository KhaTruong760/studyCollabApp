package com.studycollab.common.web;

import org.springframework.http.HttpStatus;

/**
 * Thrown by services when a request cannot be completed. {@link ApiExceptionHandler} turns it into
 * a response with the given HTTP status and a JSON body like {"message": "Room not found"}.
 *
 * Use the static methods so the status is obvious where the exception is thrown,
 * for example: throw ApiException.notFound("Room not found");
 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	public ApiException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

	/** 400: the request itself is wrong, for example an empty room name. */
	public static ApiException badRequest(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, message);
	}

	/** 403: we know who you are, but you are not allowed to do this. */
	public static ApiException forbidden(String message) {
		return new ApiException(HttpStatus.FORBIDDEN, message);
	}

	/** 404: the thing does not exist, or you are not allowed to know that it exists. */
	public static ApiException notFound(String message) {
		return new ApiException(HttpStatus.NOT_FOUND, message);
	}

	/** 409: the request clashes with what is already there, for example adding someone who is already a member. */
	public static ApiException conflict(String message) {
		return new ApiException(HttpStatus.CONFLICT, message);
	}

	/** 410: this used to work but doesn't any more, for example an expired invite link. */
	public static ApiException gone(String message) {
		return new ApiException(HttpStatus.GONE, message);
	}

}
