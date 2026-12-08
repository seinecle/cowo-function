package net.clementlevallois.cowo.controller;

import java.util.concurrent.CancellationException;
import java.util.function.ObjIntConsumer;

/** Receives the stages of one analysis, in order. */
@FunctionalInterface
public interface CowoProgress {
    CowoProgress NONE = stage -> {};

    void report(CowoStage stage);

    /** Maps stages to the messages and percentages expected by existing web clients. */
    static CowoProgress forMessages(boolean historical, ObjIntConsumer<String> send) {
        return stage -> {
            if (historical) {
                send.accept(stage.historicalMessage, stage.historicalPercent);
            } else if (stage.translationKey != null) {
                send.accept(stage.translationKey, stage.percent);
            }
        };
    }

    static void checkCancellation() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Cowo analysis interrupted");
        }
    }
}
