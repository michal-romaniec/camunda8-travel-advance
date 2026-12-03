package pl.romaniec.traveladvance.request;

/**
 * Names of the "wniosek-zaliczka" process variables, as used in BPMN, DMN and forms.
 * <p>
 * Camunda best practices ("Handling data in processes") recommend collecting variable names
 * of a process definition in constants. Their example uses an interface; a final class is used here
 * to avoid the "constant interface" anti-pattern.
 */
public final class AdvanceRequestVariables {

    private AdvanceRequestVariables() {
    }

    // request form
    public static final String EMPLOYEE = "wnioskujacy";
    public static final String TRIP_TYPE = "typDelegacji";
    public static final String PURPOSE = "cel";
    public static final String AMOUNT = "kwota";
    public static final String CURRENCY = "waluta";
    public static final String BANK_ACCOUNT = "rachunek";

    // currency conversion
    public static final String AMOUNT_PLN = "kwotaPln";
    public static final String RATE = "kurs";
    public static final String RATE_DATE = "dataKursu";
    public static final String RATE_TABLE = "tabelaKursu";

    // approval
    public static final String APPROVAL_REQUIRED = "wymaganaAkceptacja";
    public static final String MANAGER = "manager";
    public static final String DECISION = "decyzja";
    public static final String COMMENT = "komentarz";

    // payment
    public static final String PAYMENT_DATE = "dataPrzelewu";
    public static final String PAID_AMOUNT = "kwotaWyplacona";
    public static final String PAYMENT_CURRENCY = "walutaWyplaty";
    public static final String STATUS = "status";

    // notification (element template "Powiadomienie aktora", also used in the NBP process)
    public static final String NOTIFICATION_KIND = "rodzajPowiadomienia";
    public static final String RECIPIENT = "adresat";
    public static final String TEXT = "tresc";
    public static final String MAIL_TO = "mailTo";
}
