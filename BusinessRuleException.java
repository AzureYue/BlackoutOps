package blackoutops;

/**
 * Custom checked exception thrown when a deterministic domain business rule
 * (such as Duplicate Active Facility Lock or Mandatory Containment Gate) is violated.
 */
public class BusinessRuleException extends Exception {

    /**
     * Constructs a BusinessRuleException with a default violation message.
     */
    public BusinessRuleException() {
        super("Operation blocked by BlackoutOps continuity business rule.");
    }

    /**
     * Constructs a BusinessRuleException with a specific detail message.
     *
     * @param message detail explanation of the business rule violation
     */
    public BusinessRuleException(String message) {
        super(message);
    }
}
