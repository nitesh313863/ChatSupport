package com.chat.support.dto.response;

import com.chat.support.constant.ApplicationConstant;
import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Builder
public class ResponseModel<T> {

	private String message;

	private String status;

	private int statusCode;

	private T data;
	
	private boolean success;
	
	private String error;


	public ResponseModel(String message, int statusCode, String status) {
		this.message = message;
		this.status = status;
		this.statusCode = statusCode;
	}
	
	public ResponseModel(String message, int statusCode, String status, boolean success, T data) {
		this.message = message;
		this.statusCode = statusCode;
        this.status = status;      
        this.success = success;
        this.data = data;
       
    }
    
    public ResponseModel(String message, int statusCode, String status, boolean success) {
    	this.message = message;
    	this.statusCode = statusCode;
        this.status = status;       
        this.success = success;
    }
    
    public ResponseModel(String message, int statusCode, String status, T data) {
    	 this.message = message;
    	this.data = data;	   
	    this.status = status;
	    this.statusCode = statusCode;
	}
    
    

    // Constructor for error responses
    public ResponseModel(String message, int statusCode, String status, boolean success, String error) {
    	this.message = message;
    	this.statusCode = statusCode;
        this.status = status;
        this.success = success;
        this.error = error;
        this.data = null;
    }

    
    

    public ResponseModel(String message, int statusCode, T data) {
        this.message = message;
        this.statusCode = statusCode;
        this.data = data;
    }

	public static <T> ResponseModel<T> success(String message, T data) {
		return new ResponseModel<>(
				message,
				ApplicationConstant.OK,
				ApplicationConstant.SUCCESS,
				true,
				data
		);
	}
   

}
