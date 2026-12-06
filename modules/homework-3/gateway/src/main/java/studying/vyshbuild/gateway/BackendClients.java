package studying.vyshbuild.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import studying.vyshbuild.contract.AnalysisReport;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;

@Component
class BackendClients {
    private final RestClient store;
    private final RestClient analyze;

    BackendClients(@Value("${vyshbuild.store}") String storeUrl,
                   @Value("${vyshbuild.analyze}") String analyzeUrl) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var storeRequests = new JdkClientHttpRequestFactory(http);
        storeRequests.setReadTimeout(Duration.ofSeconds(3));
        var analyzeRequests = new JdkClientHttpRequestFactory(http);
        analyzeRequests.setReadTimeout(Duration.ofSeconds(8));
        store = RestClient.builder().baseUrl(storeUrl).requestFactory(storeRequests).build();
        analyze = RestClient.builder().baseUrl(analyzeUrl).requestFactory(analyzeRequests).build();
    }

    void store(UUID id, byte[] bytes) {
        var response = store.put().uri("/internal/artifacts/{id}", id)
                .contentType(MediaType.APPLICATION_OCTET_STREAM).body(bytes).retrieve().toBodilessEntity();
        if (!HttpStatus.NO_CONTENT.equals(response.getStatusCode())) {
            throw new RestClientException("Store returned " + response.getStatusCode() + " instead of 204");
        }
    }

    AnalysisReport analyze(UUID id, String filename) {
        var response = analyze.put().uri(builder -> builder.path("/internal/reports/{id}")
                .queryParam("filename", "{filename}").build(id, filename))
                .retrieve().toEntity(AnalysisReport.class);
        if (!HttpStatus.OK.equals(response.getStatusCode()) || response.getBody() == null) {
            throw new RestClientException("Analyze did not return a report with status 200");
        }
        return response.getBody();
    }
}
