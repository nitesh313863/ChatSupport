package com.chat.support.exception;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ApisException extends RuntimeException {

	private final String message;	
	private final int statusCode;
	private final Object data;
	
	
	 public ApisException(String message, int statusCode) {
	        this(message, statusCode, null);
	    }

	    // Constructor with data
	    public ApisException(String message, int statusCode, Object data) {
	        super(message);
	        this.message = message;
	        this.statusCode = statusCode;	        
	        this.data = data;
	    }
	
	

}
