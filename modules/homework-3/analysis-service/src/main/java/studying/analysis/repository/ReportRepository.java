package studying.analysis.repository;

import org.springframework.stereotype.Repository;
import studying.analysis.model.BuildReport;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Repository
public class ReportRepository {
    private final Map<UUID, BuildReport> reports = new ConcurrentHashMap<>();

    public void save(BuildReport report) {
        reports.put(report.submissionId(), report);
    }

    public Optional<BuildReport> findById(UUID submissionId) {
        return Optional.ofNullable(reports.get(submissionId));
    }

    public List<BuildReport> findByAssignmentId(String assignmentId) {
        return reports.values().stream()
                .filter(r -> r.assignmentId().equals(assignmentId))
                .collect(Collectors.toList());
    }
}
