package pl.romaniec.traveladvance.nbp;

/**
 * BPMN identifiers of the "synchronizacja-kursow-nbp" process: process id, job types and error code.
 * Consistency of job types with the BPMN files is checked by JobTypesTest.
 * <p>
 * Final class instead of an interface (as in the Camunda example) to avoid the "constant interface" anti-pattern.
 */
public final class ExchangeRateJobTypes {

    private ExchangeRateJobTypes() {
    }

    public static final String PROCESS_ID = "synchronizacja-kursow-nbp";

    public static final String GET_RATES = "nbp-pobierz-kursy";
    public static final String DESIGNATE_OPERATOR = "wyznacz-operatora";
    public static final String SAVE_RATES = "zapis-kursow";

    public static final String NBP_ERROR = "NBP_ERROR";
}
