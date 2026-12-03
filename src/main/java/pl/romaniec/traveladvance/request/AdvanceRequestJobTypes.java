package pl.romaniec.traveladvance.request;

/**
 * BPMN identifiers of the "wniosek-zaliczka" process: process id and job types.
 * Consistency of job types with the BPMN files is checked by JobTypesTest.
 * <p>
 * Final class instead of an interface (as in the Camunda example) to avoid the "constant interface" anti-pattern.
 */
public final class AdvanceRequestJobTypes {

    private AdvanceRequestJobTypes() {
    }

    public static final String PROCESS_ID = "wniosek-zaliczka";

    public static final String CONVERT_TO_PLN = "przelicz-pln";
    public static final String ASSIGN_MANAGER = "wyznacz-managera";
    public static final String SAVE_STATUS = "zapisz-status";
    /** Generic notification worker, also used in the NBP process. */
    public static final String NOTIFY = "powiadomienie";
}
