package net.clementlevallois.cowo.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import net.clementlevallois.utils.Clock;

/** Compatibility for existing Java callers of cowo-core 1.0. Use CowoFunction for new callers. */
@Deprecated
public class CowoFunction_god_class {
    private String callbackURL;
    private String jobId;
    private boolean flattenToAScii;
    private boolean silentClock = true;
    private boolean skipContentInParentheses;
    private boolean removeLeaves;

    public String analyze(TreeMap<Integer, String> lines, String langCodes, Set<String> userStopwords,
                          int minChar, boolean repStop, boolean isSci, boolean rmNames, boolean rmAccents,
                          int minCooc, int minTerm, String corr, int maxNGram, boolean lemmatize) {

        CowoConfig config = CowoConfig.historical();
        config.setArguments(lines, langCodes, userStopwords, minChar, repStop, isSci, rmNames, rmAccents,
                minCooc, minTerm, corr, maxNGram, lemmatize);
        config.flattenToAscii = flattenToAScii;
        config.skipContentInParentheses = skipContentInParentheses;
        config.removeLeaves = removeLeaves;
        Clock clock = new Clock("CoWo analysis", silentClock);
        try {
            return new CowoFunction().analyze(config, JobNotifier.historical(callbackURL, jobId));
        } finally {
            clock.closeAndPrintClock();
        }
    }

    public void setFlattenToAScii(boolean flattenToAScii) {
        this.flattenToAScii = flattenToAScii;
    }

    public void setSilentClock(boolean silentClock) {
        this.silentClock = silentClock;
    }

    public void setSkipContentInParentheses(boolean skip) {
        this.skipContentInParentheses = skip;
    }

    public void setRemoveLeaves(boolean remove) {
        this.removeLeaves = remove;
    }

    public void setSessionIdAndCallbackURL(String callbackURL, String jobId) {
        this.callbackURL = callbackURL;
        this.jobId = jobId;
    }

    public void setSessionIdAndCallbackURL(String unused, String callbackURL, String jobId) {
        setSessionIdAndCallbackURL(callbackURL, jobId);
    }

    public static void main(String[] args) throws IOException {
        CowoFunction_god_class cowo = new CowoFunction_god_class();
        if (args.length != 2) {
            System.out.println("Usage: CowoFunction_god_class <input corpus> <output.gexf>");
            return;
        }
        Path path = Path.of(args[0]);
        if (!Files.exists(path)) {
            System.out.println("File not found for test: " + path);
            return;
        }
        List<String> readAllLines = Files.readAllLines(path, StandardCharsets.ISO_8859_1);
        TreeMap<Integer, String> mapOfLines = new TreeMap<>();
        int i = 0;
        for (String line : readAllLines) {
            mapOfLines.put(i++, line);
        }
        cowo.setSilentClock(false);
        cowo.setRemoveLeaves(true);
        Set<String> stopwords = Set.of("consumer", "consumers", "textual", "marketing");
        String graph = cowo.analyze(mapOfLines, "pt", stopwords, 3, false, true, true, true, 2, 4, "pmi", 4, true);
        Files.writeString(Path.of(args[1]), graph);
    }
}
