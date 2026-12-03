package pl.romaniec.traveladvance.nbp;

/**
 * Names of the "synchronizacja-kursow-nbp" process variables, as used in BPMN and the operator task.
 * <p>
 * Camunda best practices ("Handling data in processes") recommend collecting variable names
 * of a process definition in constants. Their example uses an interface; a final class is used here
 * to avoid the "constant interface" anti-pattern.
 */
public final class ExchangeRateVariables {

    private ExchangeRateVariables() {
    }

    public static final String OPERATOR = "operator";
    public static final String TABLE_NUMBER = "numerTabeli";
    public static final String TABLE_DATE = "dataTabeli";
    public static final String RATE_EUR = "kursEur";
    public static final String RATE_USD = "kursUsd";
    /** Operator decision: manual rates (RECZNY) or import retry (PONOW). */
    public static final String SAVE_MODE = "zapis";
    /** Set by the NBP_ERROR BPMN error. */
    public static final String ERROR_MESSAGE = "errorMessage";
}
