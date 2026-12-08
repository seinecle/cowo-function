package net.clementlevallois.cowo.controller;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class TextMiningServiceStopwordsTest {

    private static final String STATIC_FILES_PROPERTY = "umigon.static.files.dir";
    private String originalStaticFilesRoot;

    @BeforeEach
    void rememberOriginalRoot() {
        originalStaticFilesRoot = System.getProperty(STATIC_FILES_PROPERTY);
        TextMiningService.resetStopwordRuntimeValidationForTests();
    }

    @AfterEach
    void restoreOriginalRoot() {
        if (originalStaticFilesRoot == null) {
            System.clearProperty(STATIC_FILES_PROPERTY);
        } else {
            System.setProperty(STATIC_FILES_PROPERTY, originalStaticFilesRoot);
        }
        TextMiningService.resetStopwordRuntimeValidationForTests();
    }

    @Test
    void shouldFilterPureFrenchStopwordNgramsFromPipelineOutput() {
        System.setProperty(STATIC_FILES_PROPERTY, siblingStaticFilesRoot().toString());

        CowoConfig config = new CowoConfig();
        config.mapOfLines = new TreeMap<>();
        config.mapOfLines.put(0, "dans cette maison verte");
        config.mapOfLines.put(1, "dans cette maison calme");
        config.mapOfLines.put(2, "dans cette maison verte");
        config.mapOfLines.put(3, "dans cette maison calme");
        config.mapOfLines.put(4, "dans cette maison ouverte");
        config.languageCodes = "fr";
        config.userSuppliedStopwords = Set.of();
        config.minCharNumber = 3;
        config.minTermFreq = 1;
        config.maxNGram = 2;
        config.lemmatize = false;
        config.removeAccents = false;

        DataManager dataManager = new TextMiningService().process(config, new JobNotifier("", ""));
        List<String> retainedTerms = dataManager.getListOfnGramsGlobal().stream()
                .map(ngram -> ngram.getOriginalFormLemmatized())
                .toList();

        assertFalse(retainedTerms.isEmpty());
        assertFalse(retainedTerms.contains("dans"));
        assertFalse(retainedTerms.contains("cette"));
        assertFalse(retainedTerms.contains("dans cette"));
    }

    private Path siblingStaticFilesRoot() {
        return Path.of(System.getProperty("user.dir")).getParent().resolve("umigon-static-files");
    }
}
