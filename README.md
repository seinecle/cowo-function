# Cowo

Turn your texts into networks.

# A replacement for the older cowo version

This the new version of a project (also named cowo) which I had developed in the early 2010s.

Cowo (older version) was one of my first coding projects.
It is very badly written and unmaintanable, this is why I dropped it.
You can find the archived version of this older version [here](https://github.com/seinecle/Cowo).

## Java API

Call `CowoFunction.analyze(CowoConfig)` with numbered input lines, language codes, stopwords and graph options. It returns GEXF text on success and a string beginning with `Error during analysis: ` on failure. For ordered progress and exception handling, pass a `CowoProgress` listener to `analyze(config, listener)`. A listener receives one `CowoStage` per stage reached. Use `CowoProgress.NONE` to propagate failures without reporting progress. Interrupting the analysis thread cancels at stage or layout checkpoints and preserves the interrupt flag.

`TextMiningService` prepares and counts terms using the [lightweight lemmatizer](https://github.com/seinecle/umigon-lemmatizer-lightweight) and [Umigon stopwords](https://github.com/seinecle/umigon-static-files). `GephiGraphBuilder` counts co-occurrences, builds the graph and exports it. Concurrent Cowo jobs can analyze text independently. They take the same lock while creating, laying out and exporting their Gephi projects. During that section a per-job worker delivers progress. Analysis waits for its own outstanding notifications after releasing the lock, so the caller can send its completion message after the final progress update.

## Dense graphs

The minimum number of occurrences for a pair to survive is 2 below 50,000 distinct candidate pairs, 3 from 50,000, 4 from 80,000 and 5 from 110,000. The existing `minCoocFreq` argument is accepted for compatibility. The engine selects the threshold from the candidate count.

If more than 50,000 pairs survive, the graph keeps at most 50 times the number of distinct terms in those pairs. The most frequent pairs take precedence. At the cutoff, endpoint labels break frequency ties.

## Compatibility and checks

In December 2025 the original HTTP route kept the old Java implementation when the workflow route adopted `CowoConfig`. Both routes now use this engine. The original route selects `CowoConfig.historical()` for its text filtering, ForceAtlas2 layout and GEXF export settings, and supplies a listener using `CowoProgress.forMessages(true, sender)` for the original callback messages and percentages. The workflow uses `false` for localized messages. The application owns HTTP delivery. The library retains `JobNotifier` for existing Java callers. The deprecated Java class `CowoFunction_god_class` forwards existing callers to the same engine. Make changes to text or graph processing in the shared classes.

Run `mvn clean test` from the repository root. The [graph tests](src/test/java/net/clementlevallois/cowo/controller/CowoGraphTest.java) check lemmatized labels through both Java entry points and exercise the dense-graph cutoff with 50,403 candidate pairs.

# License

[MIT License](LICENCE.md).

# Author and attribution

Author: Clement Levallois

If you use Cowo in an academic context, please cite:

Levallois, C., Clithero, J. A., Wouters, P., Smidts, A., & Huettel, S. A. (2012). Translating upwards: linking the neural and social sciences via neuroeconomics. Nature Reviews Neuroscience, 13(11), 789-797.

# Contact

[Clement Levallois](https://twitter.com/seinecle)
