package studying.vyshbuild.contract;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AnalysisReport(List<Check> checks) {
    public AnalysisReport {
        checks = List.copyOf(checks);
        if (checks.isEmpty()) {
            throw new IllegalArgumentException("Пустой отчёт");
        }
    }

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public boolean passed() {
        return checks.stream().allMatch(Check::passed);
    }

    public record Check(String code, boolean passed, String message) { }
}
