package com.chat.support.exception;

import com.chat.support.constant.ApplicationConstant;
import com.chat.support.dto.response.ResponseModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.server.MethodNotAllowedException;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {


	private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);



	@ExceptionHandler(ApisException.class)
	public ResponseEntity<ResponseModel> handleAppException(ApisException ex) {
	    logger.error("Handled exception: {}", ex.getMessage(), ex);

	    ResponseModel response = new ResponseModel(
	            ex.getMessage(),
	            ex.getStatusCode(),
	            ApplicationConstant.ERROR,
	            false,
	            ex.getData()
	    );

	    HttpStatus httpStatus = HttpStatus.resolve(ex.getStatusCode());
	    if (httpStatus == null) {
	        httpStatus = HttpStatus.INTERNAL_SERVER_ERROR;
	    }

	    return new ResponseEntity<>(response, httpStatus);
	}

	/**
     * Access Denied
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ResponseModel<String>> handleAccessDeniedException(AccessDeniedException ex) {
        ResponseModel<String> response = new ResponseModel<>("Access Denied",HttpStatus.FORBIDDEN.value(),"FORBIDDEN",false,ex.getMessage());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    @ExceptionHandler(MethodNotAllowedException.class)
    public ResponseEntity<ResponseModel> handleMethodNotAllowedException(MethodNotAllowedException ex) {
        logger.warn("Method not allowed: {}", ex.getMessage(), ex);
        ResponseModel response = new ResponseModel<>(
                ApplicationConstant.METHOD_NOT_ALLOWED,
                ApplicationConstant.METHOD_NOT_ALLOWED_CODE,
                ApplicationConstant.ERROR,
                false,
                ex.getMessage()
        );
        return new ResponseEntity<>(response, HttpStatus.METHOD_NOT_ALLOWED);
    }


	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ResponseModel> handleValidationExceptions(MethodArgumentNotValidException ex) {
		logger.error("Validation error: {}", ex.getMessage(), ex);
		String errorMessage = ex.getBindingResult().getFieldErrors().stream()
				.map(DefaultMessageSourceResolvable::getDefaultMessage).collect(Collectors.joining(","));
		ResponseModel response = new ResponseModel<>(
				ApplicationConstant.VALIDATION_FAILED,
				ApplicationConstant.BAD_REQUEST_CODE,
				ApplicationConstant.ERROR,
				false,
				errorMessage
		);
		return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
	}

	@ExceptionHandler(WebExchangeBindException.class)
	public ResponseEntity<ResponseModel> handleWebExchangeBindException(WebExchangeBindException ex) {
		logger.error("Validation error: {}", ex.getMessage(), ex);
		String errorMessage = ex.getBindingResult().getFieldErrors().stream()
				.map(DefaultMessageSourceResolvable::getDefaultMessage).collect(Collectors.joining(","));
		ResponseModel response = new ResponseModel<>(
				ApplicationConstant.VALIDATION_FAILED,
				ApplicationConstant.BAD_REQUEST_CODE,
				ApplicationConstant.ERROR,
				false,
				errorMessage
		);
		return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
	}

	@ExceptionHandler(ServerWebInputException.class)
	public ResponseEntity<ResponseModel> handleServerWebInputException(ServerWebInputException ex) {
		logger.error("Request input error: {}", ex.getMessage(), ex);
		ResponseModel response = new ResponseModel<>(
				ApplicationConstant.BAD_REQUEST,
				ApplicationConstant.BAD_REQUEST_CODE,
				ApplicationConstant.ERROR,
				false,
				ex.getReason()
		);
		return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
	}

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ResponseModel> handleResponseStatusException(ResponseStatusException ex) {
		logger.error("Response status exception: {}", ex.getMessage(), ex);
		HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
		if (status == null) {
			status = HttpStatus.INTERNAL_SERVER_ERROR;
		}
		String reason = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
		ResponseModel response = new ResponseModel<>(
				reason,
				status.value(),
				ApplicationConstant.ERROR,
				false,
				ex.getMessage()
		);
		return new ResponseEntity<>(response, status);
	}


	@ExceptionHandler(Exception.class)
	public ResponseEntity<ResponseModel> handleGenericException(Exception ex) {
		logger.error("Unhandled exception: {}", ex.getMessage(), ex);
		ResponseModel response = new ResponseModel<>(
				ApplicationConstant.INTERNAL_ERROR,
				HttpStatus.INTERNAL_SERVER_ERROR.value(),
				ApplicationConstant.ERROR,
				false,
				ApplicationConstant.UNEXPECTED_ERROR
		);
		return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ResponseModel<String>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {

		 logger.warn("MaxUploadSizeExceededException: {}", ex.getMessage());
         ResponseModel response = new ResponseModel<>(
	                ApplicationConstant.ALLOW_ONLY_DOCUMENT_SIZE,
	                ApplicationConstant.BAD_REQUEST_CODE,
	                ApplicationConstant.ERROR,
	                false,
	                ex.getMessage()
	        );
         return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
	}


	 @ExceptionHandler(UsernameNotFoundException.class)
	    public ResponseEntity<ResponseModel> handleUsernameNotFoundException(UsernameNotFoundException ex) {
	        ResponseModel response = new ResponseModel<>(
	                ApplicationConstant.NOT_FOUND,
	                ApplicationConstant.USER_NOT_FOUND_CODE,
	                ApplicationConstant.ERROR,
	                false,
	                ex.getMessage()
	        );
	        return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
	    }

	 @ExceptionHandler(IllegalArgumentException.class)
     public ResponseEntity<ResponseModel> handleIllegalArgumentException(IllegalArgumentException ex) {
         logger.warn("IllegalArgumentException: {}", ex.getMessage());
         ResponseModel response = new ResponseModel<>(
	                ApplicationConstant.INVALID_ARGUMENT_MESSAGE,
	                ApplicationConstant.BAD_REQUEST_CODE,
	                ApplicationConstant.ERROR,
	                false,
	                ex.getMessage()
	        );
         return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
     }

	@ExceptionHandler({ SQLException.class, SQLIntegrityConstraintViolationException.class, DataAccessException.class })
	public ResponseEntity<ResponseModel> handleSqlExceptions(Exception ex) {
		logger.error("SQL/Data access exception occurred: {}", ex.getMessage(), ex);
		ResponseModel response = new ResponseModel<>(
				ApplicationConstant.DATABASE_ERROR,
				HttpStatus.INTERNAL_SERVER_ERROR.value(),
				ApplicationConstant.ERROR,
				false,
				ApplicationConstant.DATABASE_ERROR_MESSAGE
		);
		return new ResponseEntity<>(response, HttpStatus.INTERNAL_SERVER_ERROR);
	}





}
