package net.clementlevallois.cowo.controller;

/** Progress reported by the analysis and its two existing callback formats. */
public enum CowoStage {
    TOKENIZATION("tokenization", 15, "🪓 starting tokenization"),
    NGRAMS("ngrams", 20, "🖇️ entering ngram addition"),
    STOPWORDS_INIT("stopwords_init", 25, "🧹 initializing the stopword removal"),
    REDUNDANT_NGRAMS("redundant_ngrams", 30, "➿ creating a multiset to remove redundant ngrams"),
    REMOVE_REDUNDANT(null, 35, "➿ doing the redundant ngrams removal"),
    STOPWORDS_FIRST("stopwords_first", 40, "🗑️ removing stopwords (1)"),
    CAPPING("capping", 45, "🧢 capping to 10_000 most freq ngrams"),
    LEMMATIZATION("lemmatization", 50, "💇 entering lemmatization"),
    LEMMATIZED(null, 55, "💇 finishing up lemmatization"),
    STOPWORDS_SECOND("stopwords_second", 60, "🧺 second round of stopwords removal"),
    SMALL_WORDS("small_words", 65, "✏️ removal of small words and digits"),
    COUNTING("counting", 70, "🖩counting ngrams"),
    COOCCURRENCES("cooccurrences", 75, "🧠 calculating cooccurrences"),
    CLEANING_EDGES("cleaning_edges", 80, "🧹 removing infrequent cooc"),
    ADDING_NODES("adding_nodes", 85, "⚽ adding nodes to graph"),
    ADDING_EDGES("adding_edges", 90, "🔗 adding edges to graph"),
    LAYOUT("layout", 95, "🗺️ applying a Force Atlas mapping"),
    EXPORTING("exporting", 98, "🛥️ exporting graph", 95);

    final String translationKey;
    final int percent;
    final String historicalMessage;
    final int historicalPercent;

    CowoStage(String key, int percent, String historicalMessage) {
        this(key, percent, historicalMessage, percent);
    }

    CowoStage(String key, int percent, String historicalMessage, int historicalPercent) {
        this.translationKey = key == null ? null : "@i18n:progress.cowo." + key;
        this.percent = percent;
        this.historicalMessage = historicalMessage;
        this.historicalPercent = historicalPercent;
    }
}
