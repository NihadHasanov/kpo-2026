package studying.analysis.model;

import java.time.Instant;
import java.util.UUID;

public record BuildReport(UUID submissionId, String assignmentId, String status,
                          String details, boolean success, Instant analyzedAt) {}
