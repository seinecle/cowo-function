package net.clementlevallois.cowo.controller;

import java.util.Set;
import java.util.TreeMap;

public class CowoConfig {
    // Input Data
    public TreeMap<Integer, String> mapOfLines;
    public String languageCodes; // e.g., "en,fr"

    // Text Cleaning Options
    public Set<String> userSuppliedStopwords;
    public boolean replaceStopwords = false;
    public int minCharNumber = 3;
    public boolean isScientificCorpus = false;
    public boolean removeFirstNames = false;
    public boolean removeAccents = true;
    public boolean removeLeaves = false;
    public boolean skipContentInParentheses = false;
    public boolean flattenToAscii = false;
    public int maxNGram = 4;
    public boolean lemmatize = true;

    // Graph Options
    public int minCoocFreq = 2;
    public int minTermFreq = 4;
    public String typeCorrection = "pmi"; // "pmi" or "none"

    final boolean historicalDefaults;

    public CowoConfig() {
        this(false);
    }

    private CowoConfig(boolean historicalDefaults) {
        this.historicalDefaults = historicalDefaults;
    }

    /** Preserves the original Java API's text filtering, layout and export settings. */
    public static CowoConfig historical() {
        return new CowoConfig(true);
    }

    void setArguments(TreeMap<Integer, String> lines, String languageCodes, Set<String> userStopwords,
            int minCharNumber, boolean replaceStopwords, boolean scientificCorpus, boolean removeFirstNames,
            boolean removeAccents, int minCoocFreq, int minTermFreq, String typeCorrection, int maxNGram,
            boolean lemmatize) {
        this.mapOfLines = lines;
        this.languageCodes = languageCodes;
        this.userSuppliedStopwords = userStopwords;
        this.minCharNumber = minCharNumber;
        this.replaceStopwords = replaceStopwords;
        this.isScientificCorpus = scientificCorpus;
        this.removeFirstNames = removeFirstNames;
        this.removeAccents = removeAccents;
        this.minCoocFreq = minCoocFreq;
        this.minTermFreq = minTermFreq;
        this.typeCorrection = typeCorrection;
        this.maxNGram = maxNGram;
        this.lemmatize = lemmatize;
    }
}
