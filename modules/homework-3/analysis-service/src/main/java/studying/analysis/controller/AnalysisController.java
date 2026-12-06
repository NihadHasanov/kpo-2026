package studying.analysis.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import studying.analysis.model.BuildReport;
import studying.analysis.repository.ReportRepository;
import studying.analysis.service.BuildAnalyzer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {
    private final ReportRepository repository;
    private final BuildAnalyzer analyzer;

    public AnalysisController(ReportRepository repository, BuildAnalyzer analyzer) {
        this.repository = repository;
        this.analyzer = analyzer;
    }

    @PostMapping("/analyze")
    public ResponseEntity<BuildReport> analyze(@RequestBody AnalyzeRequest request) {
        String result = analyzer.checkBuild(request.filePath());
        boolean success = result.startsWith("SUCCESS");

        BuildReport report = new BuildReport(
                request.submissionId(), request.assignmentId(),
                success ? "SUCCESS" : "FAILED", result, success, Instant.now()
        );
        repository.save(report);
        return ResponseEntity.ok(report);
    }

    @GetMapping("/reports/{submissionId}")
    public ResponseEntity<BuildReport> getReport(@PathVariable UUID submissionId) {
        return repository.findById(submissionId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/assignments/{assignmentId}/reports")
    public List<BuildReport> getByAssignment(@PathVariable String assignmentId) {
        return repository.findByAssignmentId(assignmentId);
    }

    public record AnalyzeRequest(UUID submissionId, String assignmentId, String filePath) {}
}
