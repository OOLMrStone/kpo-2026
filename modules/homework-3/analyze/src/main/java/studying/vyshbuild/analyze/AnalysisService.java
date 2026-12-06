package studying.vyshbuild.analyze;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import studying.vyshbuild.contract.AnalysisReport;

import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;

@Service
class AnalysisService {
    private final ReportRepository reports;
    private final ArtifactInspector inspector;
    private final RestClient store;

    AnalysisService(ReportRepository reports, ArtifactInspector inspector,
                    @Value("${vyshbuild.store}") String storeUrl) {
        this.reports = reports;
        this.inspector = inspector;
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(3));
        this.store = RestClient.builder().baseUrl(storeUrl).requestFactory(requests).build();
    }

    AnalysisReport analyze(UUID id, String filename) throws IOException {
        var previous = reports.find(id);
        if (previous.isPresent()) {
            return previous.get();
        }
        byte[] bytes;
        try {
            var response = store.get().uri("/internal/artifacts/{id}", id).retrieve().toEntity(byte[].class);
            if (!HttpStatus.OK.equals(response.getStatusCode())) {
                throw new RestClientException("Store did not return an artifact with status 200");
            }
            bytes = response.getBody();
        } catch (RestClientException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Store не отдал артефакт", e);
        }
        // У пустого HTTP-тела Spring возвращает null. Это пустой артефакт, если ответ был 200.
        return reports.saveOnce(id, inspector.inspect(filename, bytes == null ? new byte[0] : bytes));
    }
}
