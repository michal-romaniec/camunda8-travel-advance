package pl.romaniec.traveladvance.nbp;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * NBP API client for import currency rates
 */
@Component
public class NbpClient {

    private final RestClient rest;
    private final String tablePath;

    public NbpClient(RestClient.Builder builder,
                     @Value("${nbp.url}") String url,
                     @Value("${nbp.table-path}") String tablePath) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.rest = builder.baseUrl(url).requestFactory(factory).build();
        this.tablePath = tablePath;
    }

    public TableA[] getTablesA() {
        TableA[] result = rest.get()
                .uri(tablePath)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(TableA[].class);
        if (result == null || result.length == 0) {
            throw new IllegalStateException("Niepowodzenie przy próbie pobrania kursów NBP");
        }
        return result;
    }

    /** {"table":"A","no":"231/A/NBP/2026","effectiveDate":"2026-11-27","rates":[...]} */
    public record TableA(String table, String no, LocalDate effectiveDate, List<Rate> rates) {
    }

    public record Rate(String currency, String code, BigDecimal mid) {
    }
}
