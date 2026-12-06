package studying.storage.model;

import java.time.Instant;
import java.util.UUID;

public record Submission(UUID id, String studentName, String assignmentId,
                         String filePath, long size, Instant createdAt) {}
