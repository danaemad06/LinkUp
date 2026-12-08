package com.linkup.benchmark;

import com.linkup.model.Acknowledgment;
import com.linkup.model.DeliveryRequest;
import com.linkup.model.Message;
import com.linkup.model.SendRequest;
import com.linkup.repository.GroupMessageRepository.GroupMessage;
import com.linkup.repository.GroupRepository.GroupInfo;
import com.linkup.service.AuthService;
import com.linkup.service.GroupMessageService;
import com.linkup.service.GroupMessageService.SendResult;
import com.linkup.service.GroupService;
import com.linkup.service.MessageService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Server-side benchmark: private message vs group messages of different sizes.
 *
 * WHAT IS MEASURED (server side only, one JVM, no network, local SQLite file):
 *   store_ms          time to accept and store the message
 *   store_and_read_ms time from the start of the send until EVERY recipient has read the
 *                     message back through the normal read call (private: synchronizeMessages,
 *                     group: history after the recipient's last seen server ID)
 *
 * WHAT IS NOT MEASURED: Wi-Fi, HTTP, WebSocket push or phone rendering. These numbers are NOT
 * end-to-end delivery latency and must be reported as server-side store-and-read time.
 *
 * This class is named *Benchmark so Maven's normal "mvn test" does NOT run it.
 * Run it from Eclipse: right-click the class, Run As > JUnit Test.
 * Raw results and a summary are written to docs/benchmarks/.
 */
@SpringBootTest
class ServerSideDeliveryBenchmark {

    private static final String RUN_ID = String.valueOf(System.currentTimeMillis());
    private static final int WARMUP_RUNS = 10;
    private static final int RECORDED_RUNS = 30;
    private static final int[] GROUP_SIZES = {2, 3, 10, 50};

    // A fresh database file for every run, so earlier runs cannot slow this one down
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:target/linkup-benchmark-" + RUN_ID + ".db");
    }

    @Autowired
    private AuthService authService;

    @Autowired
    private GroupService groupService;

    @Autowired
    private GroupMessageService groupMessageService;

    @Autowired
    private MessageService messageService;

    /** One measured run. */
    private record Sample(String scenario, int recipients, int run, double storeMs, double storeAndReadMs) {
    }

    private long newUser() {
        String name = "bench_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return authService.register(name, "password123");
    }

    private static double ms(long nanos) {
        return nanos / 1_000_000.0;
    }

    @Test
    void measureServerSideStoreAndReadTimes() throws IOException {
        List<Sample> samples = new ArrayList<>();

        samples.addAll(measurePrivate());
        for (int size : GROUP_SIZES) {
            samples.addAll(measureGroup(size));
        }

        writeResults(samples);
    }

    // Private message: one sender, one recipient, using the existing message service
    private List<Sample> measurePrivate() {
        long sender = newUser();
        long recipient = newUser();
        String from = String.valueOf(sender);
        String to = String.valueOf(recipient);
        List<Sample> result = new ArrayList<>();

        for (int i = -WARMUP_RUNS; i < RECORDED_RUNS; i++) {
            String messageId = UUID.randomUUID().toString();
            SendRequest request = new SendRequest(messageId, from, to, "benchmark message " + i,
                    System.currentTimeMillis());

            long start = System.nanoTime();
            Acknowledgment ack = messageService.sendMessage(request);
            long stored = System.nanoTime();
            List<Message> received = messageService.synchronizeMessages(to);
            long done = System.nanoTime();

            // Check the work was real, outside the timed part
            assertTrue(ack.isSuccess(), "send must succeed");
            assertTrue(received.stream().anyMatch(m -> m.getMessageId().equals(messageId)),
                    "recipient must receive the message");
            messageService.acknowledgeDelivery(new DeliveryRequest(messageId, to));

            if (i >= 0) {
                result.add(new Sample("private", 1, i, ms(stored - start), ms(done - start)));
            }
        }
        return result;
    }

    // Group message: one sender, (size - 1) recipients, each reading after its own cursor
    private List<Sample> measureGroup(int size) {
        long sender = newUser();
        List<Long> others = new ArrayList<>();
        for (int i = 1; i < size; i++) {
            others.add(newUser());
        }
        GroupInfo group = groupService.createGroup(sender, "bench-" + size, others);

        Map<Long, Long> cursors = new HashMap<>();
        for (long member : others) {
            cursors.put(member, 0L);
        }

        String scenario = "group_" + size;
        List<Sample> result = new ArrayList<>();

        for (int i = -WARMUP_RUNS; i < RECORDED_RUNS; i++) {
            List<List<GroupMessage>> reads = new ArrayList<>();

            long start = System.nanoTime();
            SendResult sent = groupMessageService.send(sender, group.id(), UUID.randomUUID().toString(),
                    "benchmark message " + i);
            long stored = System.nanoTime();
            for (long member : others) {
                reads.add(groupMessageService.history(member, group.id(), cursors.get(member), 100));
            }
            long done = System.nanoTime();

            // Check the work was real, outside the timed part
            long newId = sent.message().id();
            for (List<GroupMessage> read : reads) {
                assertTrue(read.stream().anyMatch(m -> m.id() == newId), "every member must receive the message");
            }
            for (long member : others) {
                cursors.put(member, newId);
            }

            if (i >= 0) {
                result.add(new Sample(scenario, size - 1, i, ms(stored - start), ms(done - start)));
            }
        }
        return result;
    }

    private void writeResults(List<Sample> samples) throws IOException {
        Path dir = Path.of("docs", "benchmarks");
        Files.createDirectories(dir);

        // Raw results: every single run
        StringBuilder csv = new StringBuilder("scenario,recipients,run,store_ms,store_and_read_ms\n");
        for (Sample s : samples) {
            csv.append(String.format(Locale.ROOT, "%s,%d,%d,%.3f,%.3f%n",
                    s.scenario(), s.recipients(), s.run(), s.storeMs(), s.storeAndReadMs()));
        }
        Files.writeString(dir.resolve("raw-results-" + RUN_ID + ".csv"), csv.toString());

        // Summary
        StringBuilder text = new StringBuilder();
        text.append("Server-side store-and-read benchmark\n");
        text.append("Run ID: ").append(RUN_ID).append("\n");
        text.append("Java: ").append(System.getProperty("java.version"))
                .append(" | OS: ").append(System.getProperty("os.name"))
                .append(" | CPU cores: ").append(Runtime.getRuntime().availableProcessors()).append("\n");
        text.append("Warm-up runs per scenario (not recorded): ").append(WARMUP_RUNS).append("\n");
        text.append("Recorded runs per scenario: ").append(RECORDED_RUNS).append("\n");
        text.append("Timer: System.nanoTime(), milliseconds. One JVM, local SQLite file, no network.\n");
        text.append("store = accept and store. store+read = until every recipient has read the message back.\n");
        text.append("NOT end-to-end delivery latency: no Wi-Fi, HTTP, WebSocket or phone included.\n\n");
        text.append(String.format(Locale.ROOT, "%-10s %10s | %-28s | %-28s%n", "scenario", "recipients",
                "store ms (mean/median/p95)", "store+read ms (mean/median/p95)"));

        List<String> scenarios = new ArrayList<>();
        for (Sample s : samples) {
            if (!scenarios.contains(s.scenario())) {
                scenarios.add(s.scenario());
            }
        }
        for (String scenario : scenarios) {
            List<Double> store = new ArrayList<>();
            List<Double> total = new ArrayList<>();
            int recipients = 0;
            for (Sample s : samples) {
                if (s.scenario().equals(scenario)) {
                    store.add(s.storeMs());
                    total.add(s.storeAndReadMs());
                    recipients = s.recipients();
                }
            }
            text.append(String.format(Locale.ROOT, "%-10s %10d | %-28s | %-28s%n", scenario, recipients,
                    describe(store), describe(total)));
        }

        Files.writeString(dir.resolve("summary-" + RUN_ID + ".txt"), text.toString());
        System.out.println(text);
    }

    // "mean / median / p95" for a list of values
    private static String describe(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        double sum = 0;
        for (double v : sorted) {
            sum += v;
        }
        double mean = sum / sorted.size();
        double median = sorted.size() % 2 == 1
                ? sorted.get(sorted.size() / 2)
                : (sorted.get(sorted.size() / 2 - 1) + sorted.get(sorted.size() / 2)) / 2.0;
        double p95 = sorted.get((int) Math.ceil(0.95 * sorted.size()) - 1);
        return String.format(Locale.ROOT, "%.2f / %.2f / %.2f", mean, median, p95);
    }
}
