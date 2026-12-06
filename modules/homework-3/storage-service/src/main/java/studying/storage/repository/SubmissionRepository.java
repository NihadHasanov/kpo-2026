package studying.storage.repository;

import org.springframework.stereotype.Repository;
import studying.storage.model.Submission;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Repository
public class SubmissionRepository {
    private final Map<UUID, Submission> storage = new ConcurrentHashMap<>();

    public void save(Submission submission) {
        storage.put(submission.id(), submission);
    }

    public Optional<Submission> findById(UUID id) {
        return Optional.ofNullable(storage.get(id));
    }

    public List<Submission> findByAssignmentId(String assignmentId) {
        return storage.values().stream()
                .filter(s -> s.assignmentId().equals(assignmentId))
                .collect(Collectors.toList());
    }
}