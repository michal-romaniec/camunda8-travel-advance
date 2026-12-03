package pl.romaniec.traveladvance.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

import static pl.romaniec.traveladvance.request.AdvanceRequestVariables.*;

@JsonIgnoreProperties(ignoreUnknown = true)
public record NotificationVariables(
        @JsonProperty(NOTIFICATION_KIND) String kind,
        @JsonProperty(EMPLOYEE) String employee,
        @JsonProperty(MANAGER) String manager,
        @JsonProperty(PURPOSE) String purpose,
        @JsonProperty(AMOUNT_PLN) BigDecimal amountPln,
        @JsonProperty(COMMENT) String comment,
        @JsonProperty(RECIPIENT) String recipient,
        @JsonProperty(TEXT) String text) {

}

