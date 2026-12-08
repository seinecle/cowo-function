package net.clementlevallois.cowo.controller;

import java.io.StringWriter;
import java.util.*;
import net.clementlevallois.utils.Multiset;
import net.clementlevallois.umigon.model.NGram;
import org.gephi.graph.api.*;
import org.gephi.io.exporter.api.ExportController;
import org.gephi.io.exporter.plugin.ExporterGEXF;
import org.gephi.layout.plugin.forceAtlas2.ForceAtlas2;
import org.gephi.layout.plugin.forceAtlas2.ForceAtlas2Builder;
import org.gephi.project.api.Project;
import org.gephi.project.api.ProjectController;
import org.gephi.project.api.Workspace;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

public class GephiGraphBuilder {

    private static final Object GEPHI_LOCK = new Object();

    public String build(DataManager dm, CowoConfig config, JobNotifier notifier) {
        return build(dm, config, (CowoProgress) notifier);
    }

    public String build(DataManager dm, CowoConfig config, CowoProgress notifier) {

        // 1. Calculate Co-occurrences (Safe to do outside lock)
        notifier.report(CowoStage.COOCCURRENCES);
        Multiset<Cooc> listCoocTotal = calculateCoocs(dm, config);

        // 2. Filter Edges
        notifier.report(CowoStage.CLEANING_EDGES);
        Multiset<Cooc> finalCoocs = filterCoocs(listCoocTotal);

        Multiset<String> coocsStringified = new Multiset<>();
        Multiset<String> nodesInEdgesStringified = new Multiset<>();
        for (Cooc c : finalCoocs.getElementSet()) {
            int count = finalCoocs.getCount(c);
            coocsStringified.addSeveral(c.toString(), count);
            nodesInEdgesStringified.addOne(c.a.getOriginalFormLemmatized());
            nodesInEdgesStringified.addOne(c.b.getOriginalFormLemmatized());
        }

        // 3. Gephi Critical Section
        notifier.report(CowoStage.ADDING_NODES);

        try (GraphProgress delivery = new GraphProgress(notifier)) {
            return buildInWorkspace(dm, config, finalCoocs, coocsStringified, nodesInEdgesStringified, delivery);
        }
    }

    private String buildInWorkspace(DataManager dm, CowoConfig config, Multiset<Cooc> finalCoocs,
            Multiset<String> coocsStringified, Multiset<String> nodesInEdgesStringified, GraphProgress delivery) {
        synchronized (GEPHI_LOCK) {
            CowoProgress.checkCancellation();
            ProjectController pc = Lookup.getDefault().lookup(ProjectController.class);
            Project project = pc.newProject();
            try {
                Workspace workspace = project.getCurrentWorkspace();
                GraphModel gm = Lookup.getDefault().lookup(GraphController.class).getGraphModel(workspace);
                if (config.historicalDefaults) {
                    project.getProjectMetadata().setAuthor("created with nocodefunctions.com");
                    project.getProjectMetadata().setDescription("language: " + config.languageCodes
                            + "; lemmatization: " + config.lemmatize);
                } else {
                    project.getProjectMetadata().setAuthor("nocodefunctions.com");
                }
                gm.getGraph().clear();

                // Setup Columns
                Column countTermsCol = gm.getNodeTable().addColumn("countTerms", Integer.TYPE);
                Column countPairsCol = gm.getEdgeTable().addColumn("countPairs", Integer.TYPE);
                if ("pmi".equals(config.typeCorrection)) {
                    gm.getEdgeTable().addColumn("pmi", Float.TYPE);
                }

                Graph graph = gm.getGraph();
                Map<String, Node> nodesMap = new HashMap<>();
                Set<String> removedNodes = new HashSet<>();
                Set<String> validNodeLabels = nodesInEdgesStringified.getElementSet();

                // Add Nodes
                for (Map.Entry<NGram, Long> entry : dm.getnGramsAndGlobalCount().entrySet()) {
                    String label = entry.getKey().getOriginalFormLemmatized();
                    if (!validNodeLabels.contains(label)) {
                        removedNodes.add(label);
                        continue;
                    }
                    if (config.removeLeaves && nodesInEdgesStringified.getCount(label) == 1) {
                        removedNodes.add(label);
                        continue;
                    }

                    Node n = gm.factory().newNode(label);
                    n.setLabel(label);
                    n.setAttribute(countTermsCol, entry.getValue().intValue());
                    graph.addNode(n);
                    nodesMap.put(label, n);
                }

                // Add Edges
                delivery.report(CowoStage.ADDING_EDGES);
                buildEdges(graph, finalCoocs, coocsStringified, nodesMap, removedNodes, dm, config, countPairsCol);

                // Layout
                delivery.report(CowoStage.LAYOUT);
                applyLayout(gm, config.historicalDefaults);

                // Export
                delivery.report(CowoStage.EXPORTING);
                return export(workspace, config.historicalDefaults);

            } catch (java.util.concurrent.CancellationException ex) {
                throw ex;
            } catch (Exception e) {
                Exceptions.printStackTrace(e);
                throw new IllegalStateException("Graph generation failed", e);
            } finally {
                pc.removeProject(project);
            }
        }
    }

    private Multiset<Cooc> calculateCoocs(DataManager dm, CowoConfig config) {
        Multiset<Cooc> total = new Multiset<>();
        Map<String, NGram> lookup = new HashMap<>();
        for (NGram n : dm.getnGramsAndGlobalCount().keySet()) {
            lookup.put(n.getCleanedAndStrippedNgramIfCondition(config.flattenToAscii), n);
            lookup.put(n.getOriginalFormLemmatized(), n);
        }

        dm.getCleanedAndStrippedNGramsPerLine().values().forEach(lineGrams -> {
            Map<String, NGram> lineMap = new HashMap<>();
            for (String s : lineGrams) {
                if (lookup.containsKey(s)) {
                    NGram n = lookup.get(s);
                    lineMap.put(n.getOriginalFormLemmatized(), n);
                }
            }
            if (lineMap.size() > 1) {
                try {
                    List<Cooc> coocs = new PerformCombinationsOnNGrams(lineMap.values().toArray(new NGram[0])).call();
                    total.addAllFromListOrSet(coocs);
                } catch (Exception e) {
                    Exceptions.printStackTrace(e);
                }
            }
        });
        return total;
    }

    private Multiset<Cooc> filterCoocs(Multiset<Cooc> raw) {
        int min = 1;
        if (raw.getSize() >= 110_000) {
            min = 4;
        } else if (raw.getSize() >= 80_000) {
            min = 3;
        } else if (raw.getSize() >= 50_000) {
            min = 2;
        }

        List<Map.Entry<Cooc, Integer>> sorted = raw.sortDesckeepAboveMinFreq(raw, min);
        if (sorted.size() > 50_000) {
            Set<String> labels = new HashSet<>();
            for (Map.Entry<Cooc, Integer> entry : sorted) {
                labels.add(entry.getKey().a.getOriginalFormLemmatized());
                labels.add(entry.getKey().b.getOriginalFormLemmatized());
            }
            int budget = labels.size() * 50;
            if (sorted.size() > budget) {
                // Stable tie-breaking makes the same corpus retain the same edges.
                sorted.sort(Map.Entry.<Cooc, Integer>comparingByValue().reversed()
                        .thenComparing(entry -> entry.getKey().a.getOriginalFormLemmatized())
                        .thenComparing(entry -> entry.getKey().b.getOriginalFormLemmatized()));
                sorted = sorted.subList(0, budget);
            }
        }
        Multiset<Cooc> filtered = new Multiset<>();
        for (Map.Entry<Cooc, Integer> e : sorted) {
            filtered.addSeveral(e.getKey(), e.getValue());
        }
        return filtered;
    }

    private void buildEdges(Graph graph, Multiset<Cooc> coocs, Multiset<String> counts, Map<String, Node> nodes, Set<String> removed, DataManager dm, CowoConfig config, Column countCol) {
        double maxPmi = 0.00001;
        float maxCount = 0;
        Map<String, Double> pmiMap = new HashMap<>();

        // 1. Calc stats
        for (Cooc c : coocs.getElementSet()) {
            if (removed.contains(c.a.getOriginalFormLemmatized()) || removed.contains(c.b.getOriginalFormLemmatized())) {
                continue;
            }
            int count = counts.getCount(c.toString());
            long freqA = dm.getnGramsAndGlobalCount().get(c.a);
            long freqB = dm.getnGramsAndGlobalCount().get(c.b);
            double pmi = (double) count / (freqA * freqB);
            if (pmi > maxPmi) {
                maxPmi = pmi;
            }
            if (count > maxCount) {
                maxCount = count;
            }
            pmiMap.put(c.toString(), pmi);
        }

        // 2. Create Edges
        for (Cooc c : coocs.getElementSet()) {
            if (removed.contains(c.a.getOriginalFormLemmatized()) || removed.contains(c.b.getOriginalFormLemmatized())) {
                continue;
            }
            Node n1 = nodes.get(c.a.getOriginalFormLemmatized());
            Node n2 = nodes.get(c.b.getOriginalFormLemmatized());
            if (n1 == null || n2 == null) {
                continue;
            }

            int count = counts.getCount(c.toString());
            double weight;
            if ("pmi".equals(config.typeCorrection)) {
                weight = pmiMap.get(c.toString()) * 10 / maxPmi;
            } else {
                weight = (double) count * 10 / maxCount;
            }

            Edge existingEdge = graph.getEdge(n1, n2);
            if (existingEdge == null) {
                existingEdge = graph.getEdge(n2, n1);
            }

            if (existingEdge != null) {
                Number existingCount = (Number) existingEdge.getAttribute(countCol);
                int mergedCount = (existingCount != null ? existingCount.intValue() : 0) + count;
                existingEdge.setAttribute(countCol, mergedCount);
                existingEdge.setWeight(Math.max(existingEdge.getWeight(), weight));
                if ("pmi".equals(config.typeCorrection)) {
                    Number existingPmi = (Number) existingEdge.getAttribute("pmi");
                    float mergedPmi = (float) Math.max(
                            existingPmi != null ? existingPmi.doubleValue() : 0d,
                            pmiMap.get(c.toString())
                    );
                    existingEdge.setAttribute("pmi", mergedPmi);
                }
                continue;
            }

            Edge e = graph.getModel().factory().newEdge(n1, n2, 0, weight, false);
            e.setAttribute(countCol, count);
            if ("pmi".equals(config.typeCorrection)) {
                e.setAttribute("pmi", (float) pmiMap.get(c.toString()).doubleValue());
            }
            graph.addEdge(e);
        }
    }

    private void applyLayout(GraphModel gm, boolean historicalDefaults) {
        ForceAtlas2 layout = new ForceAtlas2(new ForceAtlas2Builder());
        layout.setGraphModel(gm);
        layout.resetPropertiesValues();
        layout.setScalingRatio(50d);
        layout.setAdjustSizes(false);
        layout.setBarnesHutOptimize(true);
        long durationMillis = 3000;
        if (historicalDefaults) {
            Graph graph = gm.getGraph();
            durationMillis = historicalLayoutMillis(graph.getNodeCount() + graph.getEdgeCount());
            layout.setThreadsCount(Runtime.getRuntime().availableProcessors() * 2 - 1);
            layout.setJitterTolerance(2d);
            layout.setBarnesHutTheta(2d);
        }
        layout.initAlgo();
        try {
            long start = System.nanoTime();
            while (layout.canAlgo() && System.nanoTime() - start < durationMillis * 1_000_000L) {
                CowoProgress.checkCancellation();
                layout.goAlgo();
            }
        } finally {
            layout.endAlgo();
        }
    }

    private static long historicalLayoutMillis(int graphSize) {
        if (graphSize < 500) return 300;
        if (graphSize < 1000) return 750;
        if (graphSize < 5000) return 2000;
        return 3000;
    }

    private String export(Workspace ws, boolean historicalDefaults) {
        try (StringWriter sw = new StringWriter()) {
            ExportController ec = Lookup.getDefault().lookup(ExportController.class);
            ExporterGEXF exporter = (ExporterGEXF) ec.getExporter("gexf");
            exporter.setWorkspace(ws);
            exporter.setExportDynamic(false);
            exporter.setExportPosition(true);
            if (historicalDefaults) {
                exporter.setExportMeta(true);
                exporter.setExportSize(false);
                exporter.setExportColors(false);
            }
            ec.exportWriter(sw, exporter);
            return sw.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Could not export GEXF", e);
        }
    }
}
