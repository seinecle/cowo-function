package net.clementlevallois.cowo.controller;

import jakarta.json.Json;
import jakarta.json.JsonObjectBuilder;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import org.openide.util.Exceptions;

/** HTTP adapter for existing Cowo clients. */
public class JobNotifier implements CowoProgress {

    private final String callbackURL;
    private final String jobId;
    private final CowoProgress progress;
    private static final HttpClient SHARED_CLIENT = HttpClient.newHttpClient();

    public JobNotifier(String callbackURL, String jobId) {
        this(callbackURL, jobId, false);
    }

    /** Emits the progress messages understood by original CoWo clients. */
    public static JobNotifier historical(String callbackURL, String jobId) {
        return new JobNotifier(callbackURL, jobId, true);
    }

    private JobNotifier(String callbackURL, String jobId, boolean historical) {
        this.progress = CowoProgress.forMessages(historical, this::notify);
        this.callbackURL = callbackURL;
        this.jobId = jobId;
    }

    @Override
    public void report(CowoStage stage) {
        progress.report(stage);
    }

    public void notify(String message, int progress) {
        if (callbackURL == null || callbackURL.isBlank()) {
            return;
        }
        
        JsonObjectBuilder joBuilder = Json.createObjectBuilder();
        joBuilder.add("info", "INTERMEDIARY");
        joBuilder.add("message", message);
        joBuilder.add("function", "cowo");
        joBuilder.add("progress", progress);
        joBuilder.add("jobId", jobId);
        
        send(joBuilder.build().toString());
    }

    public void notifyFailure(String message, int progress) {
        if (callbackURL == null || callbackURL.isBlank()) {
            return;
        }

        JsonObjectBuilder joBuilder = Json.createObjectBuilder();
        joBuilder.add("info", "FAILED");
        joBuilder.add("message", message != null ? message : "");
        joBuilder.add("function", "cowo");
        joBuilder.add("progress", progress);
        joBuilder.add("jobId", jobId);

        send(joBuilder.build().toString());
    }

    private void send(String payload) {
        try {
            URI uri = new URI(callbackURL);
            HttpRequest.BodyPublisher bodyPublisher = HttpRequest.BodyPublishers.ofString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .timeout(Duration.ofSeconds(5))
                    .POST(bodyPublisher)
                    .header("Content-Type", "application/json")
                    .uri(uri)
                    .build();

            SHARED_CLIENT.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException("Cowo callback interrupted");
        } catch (URISyntaxException | IOException ex) {
            System.out.println("Callback failed: " + callbackURL);
            Exceptions.printStackTrace(ex);
        }
    }
}
