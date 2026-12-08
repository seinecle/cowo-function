package net.clementlevallois.cowo.controller;

import java.io.StringReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CowoGraphTest {

    @Test
    void blockedProgressListenerDoesNotHoldTheGraphLock() throws Exception {
        CountDownLatch listenerStarted = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        List<CowoStage> stages = new ArrayList<>();
        CowoProgress listener = stage -> {
            stages.add(stage);
            if (stage == CowoStage.ADDING_EDGES) {
                listenerStarted.countDown();
                try {
                    release.await();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new CancellationException();
                }
            }
        };
        try (var jobs = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = jobs.submit(() -> new CowoFunction().analyze(smallCorpus(), listener));
            try {
                assertTrue(listenerStarted.await(15, TimeUnit.SECONDS));
                var second = jobs.submit(() -> new CowoFunction().analyze(smallCorpus(), CowoProgress.NONE));
                assertEquals(Set.of("galaxy", "telescope"), nodeLabels(second.get(10, TimeUnit.SECONDS)));
            } finally {
                release.countDown();
            }
            assertEquals(Set.of("galaxy", "telescope"), nodeLabels(first.get(10, TimeUnit.SECONDS)));
            assertEquals(List.of(CowoStage.ADDING_EDGES, CowoStage.LAYOUT, CowoStage.EXPORTING),
                    stages.subList(stages.size() - 3, stages.size()));
        }
    }

    @Test
    void interruptedAnalysisPreservesTheInterrupt() {
        CowoConfig config = smallCorpus();
        try {
            Thread.currentThread().interrupt();
            assertThrows(CancellationException.class, () -> new CowoFunction().analyze(config));
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    private CowoConfig smallCorpus() {
        CowoConfig config = CowoConfig.historical();
        TreeMap<Integer, String> lines = new TreeMap<>();
        lines.put(1, "telescopes galaxies");
        lines.put(2, "telescopes galaxies");
        config.setArguments(lines, "en", Set.of(), 3, false, false, false, false, 1, 1, "none", 1, true);
        return config;
    }

    @Test
    void bothEntrypointsExportLemmatizedNodes() throws Exception {
        TreeMap<Integer, String> lines = new TreeMap<>();
        lines.put(1, "telescopes galaxies");
        lines.put(2, "telescopes galaxies");
        String current = new CowoFunction().analyze(lines, "en", Set.of(), 3, false, false, false,
                false, 1, 1, "none", 1, true);
        String legacy = new CowoFunction_god_class().analyze(lines, "en", Set.of(), 3, false, false, false,
                false, 1, 1, "none", 1, true);

        Set<String> expected = Set.of("telescope", "galaxy");
        assertEquals(expected, nodeLabels(current));
        assertEquals(expected, nodeLabels(legacy));
    }

    @Test
    void missingLanguageResourcesReachTheJavaCaller() {
        CowoConfig config = new CowoConfig();
        config.mapOfLines = new TreeMap<>();
        config.mapOfLines.put(1, "telescopes galaxies");
        config.languageCodes = "missing-test-language";
        CowoFunction function = new CowoFunction();
        String error = function.analyze(config);
        assertTrue(error.startsWith("Error during analysis: Missing stopword list for language 'missing-test-language'"));
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> function.analyze(config, new JobNotifier(null, null)));
        assertEquals("Error during analysis: " + failure.getMessage(), error);
    }

    @Test
    void denseGraphKeepsTheFrequentPairInsideTheHistoricalEdgeBudget() throws Exception {
        int termCount = 318; // 50,403 distinct pairs
        StringJoiner line = new StringJoiner(" ");
        for (int i = 0; i < termCount; i++) {
            line.add(term(i));
        }
        TreeMap<Integer, String> corpus = new TreeMap<>();
        for (int i = 0; i < 3; i++) {
            corpus.put(i, line.toString());
        }
        corpus.put(3, term(0) + " " + term(1));
        String graph = new CowoFunction().analyze(corpus, "en", Set.of(), 3, false, false, false,
                false, 1, 1, "none", 1, false);

        int edgeCount = 0;
        boolean foundFrequentPair = false;
        XMLStreamReader reader = XMLInputFactory.newFactory().createXMLStreamReader(new StringReader(graph));
        try {
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamConstants.START_ELEMENT && reader.getLocalName().equals("edge")) {
                    edgeCount++;
                    Set<String> ends = Set.of(reader.getAttributeValue(null, "source"),
                            reader.getAttributeValue(null, "target"));
                    if (ends.equals(Set.of(term(0), term(1)))) {
                        foundFrequentPair = true;
                    }
                }
            }
        } finally {
            reader.close();
        }
        assertEquals(50 * termCount, edgeCount);
        assertTrue(foundFrequentPair, "The highest-frequency pair must survive truncation");
    }

    private static String term(int i) {
        return "quasar" + (char) ('a' + i / 26) + (char) ('a' + i % 26);
    }

    private Set<String> nodeLabels(String gexf) throws Exception {
        Set<String> labels = new HashSet<>();
        XMLStreamReader reader = XMLInputFactory.newFactory().createXMLStreamReader(new StringReader(gexf));
        try {
            while (reader.hasNext()) {
                if (reader.next() == XMLStreamConstants.START_ELEMENT && reader.getLocalName().equals("node")) {
                    labels.add(reader.getAttributeValue(null, "label"));
                }
            }
        } finally {
            reader.close();
        }
        return labels;
    }
}
