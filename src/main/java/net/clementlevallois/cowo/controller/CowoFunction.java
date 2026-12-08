package net.clementlevallois.cowo.controller;

import java.util.Set;
import java.util.TreeMap;

public class CowoFunction {

    private CowoProgress progress;

    public CowoFunction() {
        this(CowoProgress.NONE);
    }

    public CowoFunction(CowoProgress progress) {
        this.progress = java.util.Objects.requireNonNull(progress);
    }

    // Main kept for testing purposes
    public static void main(String[] args) {
        // Example usage:
        // CowoConfig config = new CowoConfig();
        // config.mapOfLines = ...;
        // config.languageCodes = "en";
        // new CowoFunction().analyze(config);
    }

    /**
     * Primary entry point using the Configuration Object.
     */
    public String analyze(CowoConfig config) {
        try {
            return analyze(config, progress);
        } catch (java.util.concurrent.CancellationException ex) {
            throw ex;
        } catch (Exception e) {
            e.printStackTrace();
            return "Error during analysis: " + e.getMessage();
        }
    }

    /** Runs the common analysis with the caller's progress reporter and propagates failures. */
    public String analyze(CowoConfig config, JobNotifier notifier) {
        return analyze(config, (CowoProgress) notifier);
    }

    public String analyze(CowoConfig config, CowoProgress notifier) {
        CowoProgress.checkCancellation();
        CowoProgress progress = stage -> {
            CowoProgress.checkCancellation();
            notifier.report(stage);
        };
        DataManager data = new TextMiningService().process(config, progress);
        return new GephiGraphBuilder().build(data, config, progress);
    }

    /**
     * Legacy wrapper to maintain backward compatibility.
     * It builds the config object and calls the main analyze method.
     */
    public String analyze(TreeMap<Integer, String> lines, String langCodes, Set<String> userStopwords, 
                          int minChar, boolean repStop, boolean isSci, boolean rmNames, boolean rmAccents, 
                          int minCooc, int minTerm, String corr, int maxNGram, boolean lemmatize) {
        
        CowoConfig config = new CowoConfig();
        config.setArguments(lines, langCodes, userStopwords, minChar, repStop, isSci, rmNames, rmAccents,
                minCooc, minTerm, corr, maxNGram, lemmatize);
        return analyze(config);
    }
    
    public void setSessionIdAndCallbackURL(String url, String id) {
        this.progress = new JobNotifier(url, id);
    }
}