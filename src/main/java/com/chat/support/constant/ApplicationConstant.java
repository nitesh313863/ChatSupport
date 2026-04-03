package com.chat.support.constant;

public interface ApplicationConstant {

	/* ================= STATUS CODES (HTTP BASED) ================= */

	public static final int OK = 200;                       // Success
	public static final int SUCCESS_CODE = 201;             // Created

	// ❗ Previously 102,103 → not valid for business errors
	public static final int ACCEPTED = 202;                 // Accepted (async)
	public static final int NOT_ACCEPTED = 406;             // Not Acceptable

	public static final int USER_NOT_FOUND_CODE = 404;      // Not Found
	public static final int BAD_REQUEST_CODE = 400;         // Bad Request
	public static final int CONFLICT = 409;                 // Conflict
	public static final int NOT_VERIFIED = 403;             // Forbidden
	public static final int USER_UNAUTHORIZED = 401;        // Unauthorized
	public static final int NOT_FOUND_CODE = 404;           // Not Found
	public static final int ERROR_CODE = 500;               // Internal Server Error
	public static final int METHOD_NOT_ALLOWED_CODE = 405;  // Method Not Allowed
	public static final int FILE_NOT_UPLOADED = 400;        // Bad Request
	public static final int ACCESS_DENIED = 403;            // Forbidden
	public static final int INTERNALSERVER_ERROR = 500;     // Internal Server Error
	public static final int ALREADY_EXISTS = 409;           // Conflict
	public static final int FORBIDDEN_CODE = 403;            // Forbidden
	public static final int INVALID_OTP_OR_EMAIL_CODE = 400;// Bad Request
	public static final int MISMATCH_PASSWORD_CODE = 400;   // Bad Request
	public static final int INVALID_DOCUMENT_OR_IMAGE_CODE = 400; // Bad Request
	public static final int INVALID_ARGUMENT = 400;         // Bad Request
	public static final int INCOMPLETE_TEST = 422;          // Unprocessable Entity
	public static final int AlREADY_COMPLETED = 409;        // Conflict
	public static final int FAILED_TO_SAVE = 500;           // Internal Server Error
	public static final int JSON_Conversion_failed = 500;   // Internal Server Error
	public static final int SERVICE_UNAVAILABLE_CODE = 503; // Service Unavailable
	public static final int EXTERNAL_SERVICE_ERROR = 502;   // Bad Gateway
	public static final int REQUEST_TIMEOUT_CODE = 504;     // Gateway Timeout
	public static final int INTERNAL_ERROR_CODE = 500;      // Internal Server Error


	/* ================= GENERAL STATUS STRINGS ================= */

	public static final String SUCCESS = "Success";
	public static final String ERROR = "Error";


	/* ================= COMMON MESSAGES ================= */

	public static final String USER_NOT_AUTHENTICATE = "User is unauthorized";
	public static final String USER_NOT_AUTHORIZED = "Unauthorized: Admin not found";
	public static final String ACCESS_DENIED_MESSAGE = "Access denied";
	public static final String FORBIDDEN_MESSAGE = "Forbidden";

	public static final String NOT_FOUND = "Data not found";
	public static final String USER_NOT_FOUND_MESSAGE = "User not found";
	public static final String USER_NOT_FOUND_THIS_EMAIL = "User not found with this email";

	public static final String BAD_REQUEST = "Bad request";
	public static final String VALIDATION_FAILED = "Validation failed";
	public static final String INVALID_ARGUMENT_MESSAGE = "Invalid argument provided";

	public static final String INTERNAL_SERVER_ERROR = "Internal server error";
	public static final String INTERNAL_ERROR = "Internal error";
	public static final String DATABASE_ERROR = "Database error";
	public static final String DATABASE_ERROR_MESSAGE = "A database error occurred";
	public static final String UNEXPECTED_ERROR = "An unexpected error occurred";

	public static final String METHOD_NOT_ALLOWED = "Method not allowed";
	public static final String HTTP_METHOD_NOT_SUPPORTED = "HTTP method not supported";

	public static final String FILE_UPLOAD_FAILED = "File upload failed";
	public static final String FILE_NOT_FOUND = "File not found";
	public static final String DOCUMENT_NOT_FOUND = "Document not found";
	public static final String VALID_FILE = "Please enter a valid file";
	public static final String ALLOW_ONLY_DOCUMENT_SIZE = "Invalid file type. File size must not exceed 20 MB";
	public static final String ALLOW_ONLY_DOCUMENT = "Invalid file type. Only documents are allowed";
	public static final String ALLOW_ONLY_IMAGE = "Invalid file type. Only PNG and JPG are allowed";

	public static final String PASSWORD_DO_NOT_MATCH = "Password and confirm password do not match";
	public static final String INVALID_OTP_OR_EMAIL = "Invalid OTP or email";
	public static final String Invalid_Or_Expire_OTP = "OTP invalid or expired";
	public static final String OTP_SEND_FAILED = "OTP send failed";
	public static final String VERIFY_OTP_FAILED = "Verify OTP failed";

	public static final String EMAIL_SEND_FAILED = "Email send failed";
	public static final String SELECT_OFFICER = "At least select minimum two officers";

	public static final String ENABLE_SUCCESS_MESSAGE = "Department user enabled successfully";
	public static final String DISABLE_SUCCESS_MESSAGE = "Department user disabled successfully";

	/* ================= FILE CONSTANTS (UNCHANGED) ================= */

	public static final String TESTS_FOLDER = "tests/";
	public static final String BDI_TEST_FILE = "beck_depression_inventory.json";
	public static final String BARRATT_TEST_FILE = "barratt_impulsivity_scale.json";
	public static final String YALE_BOCS_SCALE_TEST_FILE = "yale_brown_ocs.json";
	public static final String AGGRESSIVENESS_TEST_FILE = "buss_perry_aggression_questionnaire.json";
	public static final String CORSI_BLOCK_TEST_FILE = "corsi_block_test.json";
	public static final String FINGER_TAPPING_TEST_FILE = "finger_tapping_test.json";
	public static final String TRAIL_MAKING_TEST_FILE = "trail_making_test.json";
	public static final String WCST_TEST_FILE = "wcst.json";
	public static final String WOODS_BLOCK_TEST_FILE = "wood's_Block_Test.json";
	public static final String YBOCS_SYMPTOMS_CHECKLIST_FILE = "y_bocs_symptoms_checklist.json";
	public static final String BIG_FIVE_TEST_FILE = "big_five_sixty_items.json";
	public static final String RAVEN_MATRIX = "matrix.json";

	public static final String DEFAULT_LANGUAGE = "English";
	public static final String ASSIGNMENT_FINISHED = "FINISHED";
}
