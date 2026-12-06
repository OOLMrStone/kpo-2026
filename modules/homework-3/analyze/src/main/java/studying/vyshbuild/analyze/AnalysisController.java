package studying.vyshbuild.analyze;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import studying.vyshbuild.contract.AnalysisReport;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/internal/reports")
class AnalysisController {
    private final AnalysisService service;
    private final ReportRepository reports;

    AnalysisController(AnalysisService service, ReportRepository reports) {
        this.service = service;
        this.reports = reports;
    }

    @GetMapping("/health")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void health() { }

    @PutMapping("/{id}")
    AnalysisReport analyze(@PathVariable UUID id, @RequestParam String filename) throws IOException {
        return service.analyze(id, filename);
    }

    @GetMapping("/{id}")
    AnalysisReport find(@PathVariable UUID id) throws IOException {
        return reports.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
