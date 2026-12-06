package studying.analysis.service;

import org.springframework.stereotype.Service;
import java.io.File;

@Service
public class BuildAnalyzer {
    public String checkBuild(String filePath) {
        File file = new File(filePath);
        if (!file.exists()) {
            return "ERROR: File not found on server.";
        }
        if (file.length() == 0) {
            return "ERROR: File is empty (0 bytes).";
        }
        String name = file.getName().toLowerCase();
        if (!name.endsWith(".java") && !name.endsWith(".zip") && !name.endsWith(".txt")) {
            return "ERROR: Unsupported file format. Please upload .java, .zip or .txt";
        }
        return "SUCCESS: Heuristic checks passed.";
    }
}
