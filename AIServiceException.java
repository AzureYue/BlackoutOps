package blackoutops;

/**
 * Custom checked exception thrown when the remote AI service is unavailable,
 * unconfigured, times out, returns a non-200 HTTP status, or yields malformed JSON.
 */
public class AIServiceException extends Exception {

    /**
     * Constructs an AIServiceException with a default offline continuity message.
     */
    public AIServiceException() {
        super("AI service unavailable. Switching to offline continuity SOP.");
    }

    /**
     * Constructs an AIServiceException with a specific detail message.
     *
     * @param message detail explanation of the AI service failure
     */
    public AIServiceException(String message) {
        super(message);
    }
}
