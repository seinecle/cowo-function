package net.clementlevallois.cowo.controller;

import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Delivers graph stages in order. The analysis waits for delivery only after releasing the Gephi lock. */
final class GraphProgress implements AutoCloseable {
    private final CowoProgress listener;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());
    private CompletableFuture<Void> delivered = CompletableFuture.completedFuture(null);

    GraphProgress(CowoProgress listener) {
        this.listener = listener;
    }

    void report(CowoStage stage) {
        CowoProgress.checkCancellation();
        delivered = delivered.thenRunAsync(() -> listener.report(stage), executor);
    }

    @Override
    public void close() {
        try {
            delivered.get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException("Interrupted waiting for Cowo progress delivery");
        } catch (ExecutionException ex) {
            if (ex.getCause() instanceof RuntimeException failure) {
                throw failure;
            }
            throw new IllegalStateException("Cowo progress listener failed", ex.getCause());
        } finally {
            executor.shutdownNow();
        }
    }
}
