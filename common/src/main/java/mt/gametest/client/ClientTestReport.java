package mt.gametest.client;

import mt.MTConstants;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

final class ClientTestReport {
    private static final Logger LOGGER = MTConstants.LOGGER;
    private static final String REPORT_FILE = "midnightthoughts-clienttests.txt";
    private static final String PICTURES = "midnightthoughts-clienttests";
    private static final String RULE = "=".repeat(78);

    private enum Status { WAIT, RUN, PASS, FAIL }

    private static final class Result {
        private Status status = Status.WAIT;
        private long startedAt;
        private double seconds;
        private String reason;
        private List<String> notes = List.of();
    }

    private final String loader;
    private final Path folder;
    private final Map<ClientTestCase, Result> results = new LinkedHashMap<>();

    ClientTestReport(String loader, Path folder, List<ClientTestCase> cases) {
        this.loader = loader;
        this.folder = folder;
        for (ClientTestCase testCase : cases) results.put(testCase, new Result());
        deleteOldPictures();
        write();
    }

    private void deleteOldPictures() {
        Path pictures = folder.resolve(PICTURES);
        if (!Files.isDirectory(pictures)) return;
        try (Stream<Path> walk = Files.walk(pictures)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        } catch (IOException exception) {
            LOGGER.warn("Could not delete the pictures of the previous run: {}", exception.toString());
        }
    }

    Path pictures(ClientTestCase testCase) {
        return folder.resolve(PICTURES).resolve(testCase.id());
    }

    void started(ClientTestCase testCase) {
        Result result = results.get(testCase);
        result.status = Status.RUN;
        result.startedAt = System.currentTimeMillis();
        LOGGER.info("Client test {} started", testCase.id());
        write();
    }

    void passed(ClientTestCase testCase, List<String> notes) {
        ended(testCase, Status.PASS, notes, null);
    }

    void failed(ClientTestCase testCase, List<String> notes, Throwable error) {
        ended(testCase, Status.FAIL, notes, error.getMessage() == null ? error.toString() : error.getMessage());
    }

    private void ended(ClientTestCase testCase, Status status, List<String> notes, String reason) {
        Result result = results.get(testCase);
        result.status = status;
        result.seconds = (System.currentTimeMillis() - result.startedAt) / 1000.0;
        result.notes = List.copyOf(notes);
        result.reason = reason;
        write();
    }

    boolean allPassed() {
        return !results.isEmpty() && count(Status.PASS) == results.size();
    }

    private long count(Status status) {
        return results.values().stream().filter(result -> result.status == status).count();
    }

    void finish() {
        for (String line : lines()) LOGGER.info(line);
        LOGGER.info("The same report and the pictures were saved to {}", folder.toAbsolutePath());
    }

    private void write() {
        try {
            Files.write(folder.resolve(REPORT_FILE), lines(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private List<String> lines() {
        List<String> lines = new ArrayList<>();
        lines.add(RULE);
        lines.add(" Midnight Thoughts client tests on " + loader);
        lines.add(RULE);
        results.forEach((testCase, result) -> {
            lines.add(String.format(Locale.ROOT, " %s  %-24s %6.1f s  %s",
                    result.status, testCase.id(), result.seconds, testCase.description()));
            if (result.reason != null) lines.add("       reason: " + result.reason);
            for (String note : result.notes) lines.add("       " + note);
        });
        lines.add(RULE);
        lines.add(String.format(Locale.ROOT, " Result: %d passed, %d failed, %d not run",
                count(Status.PASS), count(Status.FAIL), count(Status.WAIT) + count(Status.RUN)));
        lines.add(RULE);
        return lines;
    }
}
