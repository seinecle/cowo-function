package net.clementlevallois.cowo.controller;

import java.util.Set;
import java.util.TreeMap;

public class CowoFunction {

    private String callbackUrl = "";
    private String jobId = "";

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
            return analyze(config, new JobNotifier(callbackUrl, jobId));
        } catch (Exception e) {
            e.printStackTrace();
            return "Error during analysis: " + e.getMessage();
        }
    }

    /** Runs the common analysis with the caller's progress reporter and propagates failures. */
    public String analyze(CowoConfig config, JobNotifier notifier) {
        DataManager data = new TextMiningService().process(config, notifier);
        return new GephiGraphBuilder().build(data, config, notifier);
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
        this.callbackUrl = url;
        this.jobId = id;
    }
}