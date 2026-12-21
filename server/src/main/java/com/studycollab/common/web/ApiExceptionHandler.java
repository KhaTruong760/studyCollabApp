package com.studycollab.common.web;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns exceptions from controllers into JSON error responses like {"message": "Room not found"}.
 *
 * We build the response here instead of letting Spring forward to its /error page,
 * so every error from the API has the same shape.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ErrorResponse> handleApiException(ApiException exception) {
		ErrorResponse body = new ErrorResponse(exception.getMessage());
		return ResponseEntity.status(exception.getStatus()).body(body);
	}

	/** The request body is not valid JSON, or has a value we can't read, like an unknown role. */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException exception) {
		ErrorResponse body = new ErrorResponse("The request body is not valid");
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
	}

	/** A value in the URL has the wrong format, like a room ID that is not a UUID. */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ErrorResponse> handleBadUrlValue(MethodArgumentTypeMismatchException exception) {
		ErrorResponse body = new ErrorResponse("Invalid value for " + exception.getName());
		return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
	}

	/**
	 * A database constraint stopped the change. Services check the rules first, so this only happens
	 * when two requests race, for example two clicks that add the same member at the same moment.
	 */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ErrorResponse> handleConstraintViolation(DataIntegrityViolationException exception) {
		ErrorResponse body = new ErrorResponse("This clashes with a change that was just made. Reload and try again");
		return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
	}

	public record ErrorResponse(String message) {
	}

}
