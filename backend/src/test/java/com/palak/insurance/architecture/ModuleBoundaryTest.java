package com.palak.insurance.architecture;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Enforces the architecture rules by reading the source, with no extra library:
 * 1. A module may use another module only through its `application` services or `events`.
 * 2. `domain` packages never import web/HTTP or persistence-repository code.
 * 3. `shared` depends on no business module.
 */
class ModuleBoundaryTest {

    private static final Path ROOT = Path.of("src/main/java/com/palak/insurance");
    private static final Set<String> MODULES = Set.of("policy", "billing", "claims", "reporting");
    private static final Set<String> PUBLIC_PACKAGES = Set.of("application", "events");
    private static final Pattern IMPORT = Pattern.compile("^import\\s+(?:static\\s+)?com\\.palak\\.insurance\\.(\\w+)\\.(\\w+)");

    @Test
    void modulesOnlyUseEachOthersPublicPackages() throws IOException {
        List<String> violations = new ArrayList<>();
        for (String module : MODULES) {
            for (Path file : javaFiles(ROOT.resolve(module))) {
                for (String line : Files.readAllLines(file)) {
                    Matcher m = IMPORT.matcher(line.strip());
                    if (!m.find()) continue;
                    String target = m.group(1);
                    String pkg = m.group(2);
                    if (MODULES.contains(target) && !target.equals(module) && !PUBLIC_PACKAGES.contains(pkg)) {
                        violations.add(ROOT.relativize(file) + " -> " + line.strip());
                    }
                }
            }
        }
        assertThat(violations).as("cross-module imports outside application/events").isEmpty();
    }

    @Test
    void domainHasNoWebOrRepositoryDependencies() throws IOException {
        List<String> violations = new ArrayList<>();
        for (String module : MODULES) {
            Path domain = ROOT.resolve(module).resolve("domain");
            if (!Files.exists(domain)) continue;
            for (Path file : javaFiles(domain)) {
                for (String line : Files.readAllLines(file)) {
                    String l = line.strip();
                    if (l.startsWith("import org.springframework.web")
                            || l.startsWith("import jakarta.servlet")
                            || l.startsWith("import org.springframework.data")
                            || l.matches("import com\\.palak\\.insurance\\.\\w+\\.(api|infrastructure|application)\\..*")) {
                        violations.add(ROOT.relativize(file) + " -> " + l);
                    }
                }
            }
        }
        assertThat(violations).as("domain must stay framework-light and inward-facing").isEmpty();
    }

    @Test
    void sharedDependsOnNoBusinessModule() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Path file : javaFiles(ROOT.resolve("shared"))) {
            for (String line : Files.readAllLines(file)) {
                Matcher m = IMPORT.matcher(line.strip());
                if (m.find() && MODULES.contains(m.group(1))) {
                    violations.add(ROOT.relativize(file) + " -> " + line.strip());
                }
            }
        }
        assertThat(violations).isEmpty();
    }

    private static List<Path> javaFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(p -> p.toString().endsWith(".java")).toList();
        }
    }
}
