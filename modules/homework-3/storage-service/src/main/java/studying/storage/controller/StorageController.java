package studying.storage.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import studying.storage.model.Submission;
import studying.storage.repository.SubmissionRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/storage")
public class StorageController {
    private final SubmissionRepository repository;
    private final Path uploadDir = Path.of("uploads");

    public StorageController(SubmissionRepository repository) throws IOException {
        this.repository = repository;
        Files.createDirectories(uploadDir);
    }

    @PostMapping("/submissions")
    public ResponseEntity<Submission> upload(
            @RequestParam("studentName") String studentName,
            @RequestParam("assignmentId") String assignmentId,
            @RequestParam("file") MultipartFile file) throws IOException {

        if (file.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }

        UUID id = UUID.randomUUID();
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null) originalFilename = "unknown";
        String safeName = Path.of(originalFilename).getFileName().toString();

        Path filePath = uploadDir.resolve(id + "_" + safeName);

        try (var inputStream = file.getInputStream()) {
            Files.copy(inputStream, filePath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }

        Submission submission = new Submission(id, studentName, assignmentId,
                filePath.toString(), file.getSize(), Instant.now());
        repository.save(submission);

        return ResponseEntity.ok(submission);
    }

    @GetMapping("/submissions/{id}")
    public ResponseEntity<Submission> getSubmission(@PathVariable UUID id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/assignments/{assignmentId}/submissions")
    public List<Submission> getByAssignment(@PathVariable String assignmentId) {
        return repository.findByAssignmentId(assignmentId);
    }
}
