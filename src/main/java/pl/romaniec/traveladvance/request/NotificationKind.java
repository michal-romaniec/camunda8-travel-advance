package pl.romaniec.traveladvance.request;

public enum NotificationKind {
    REMINDER("PRZYPOMNIENIE"),
    PAID("WYPLACONY"),
    REJECTED("ODRZUCONY"),
    OTHER("INNY");

    private final String bpmnName;
    NotificationKind(String bpmnName) {
        this.bpmnName = bpmnName;
    }

    /**
     * Maps the notification kind set in the process (element template "Powiadomienie aktora") to the enum.
     *
     * @param name value of the {@code rodzajPowiadomienia} process variable, e.g. "PRZYPOMNIENIE"
     * @return matching notification kind
     * @throws IllegalArgumentException if the value is missing or unknown (model configuration error)
     */
    public static NotificationKind fromBpmn(String name) {
        for (NotificationKind kind : values()) {
            if (kind.bpmnName.equals(name))
                return kind;
        }
        throw new IllegalArgumentException("Unknown notification kind: " + name);
    }
}
