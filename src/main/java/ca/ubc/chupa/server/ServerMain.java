package ca.ubc.chupa.server;

import java.io.IOException;
import java.nio.file.Path;

import ca.ubc.chupa.model.OccupancyRepository;
import ca.ubc.chupa.model.StudySpotRepository;

/**
 * Entry point that starts the CHUPA server.
 *
 * <p>Usage: {@code ServerMain [datasetPath] [port]}, defaulting to {@code data/study_spaces.json}
 * and port 8080. Exits with an error message if the dataset cannot be read or parsed (R28).
 */
public final class ServerMain {

    private ServerMain() {}

    public static void main(String[] args) {
        Path dataset = Path.of(args.length > 0 ? args[0] : "data/study_spaces.json");
        int port;
        try {
            port = args.length > 1 ? Integer.parseInt(args[1]) : 8080;
        } catch (NumberFormatException e) {
            System.err.println("Port must be a number, got: " + args[1]);
            System.exit(2);
            return;
        }

        StudySpotRepository repo;
        OccupancyRepository occupancy;
        try {
            repo = StudySpotRepository.load(dataset);
            occupancy = new OccupancyRepository(repo, Path.of("data", "occupancy_reports.json"));
            occupancy.load();
        } catch (IOException e) {
            System.err.println("Startup error: " + e.getMessage());
            System.exit(1);
            return;
        }
        repo.getWarnings().forEach(w -> System.err.println("Dataset warning: " + w));
        occupancy.getWarnings().forEach(w -> System.err.println("Occupancy warning: " + w));

        StudySpotServer server = new StudySpotServer(repo, occupancy, port, dataset);
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        System.out.println("CHUPA server running on http://localhost:" + port
                + "/ (web interface, " + repo.getAll().size() + " study spaces). Press Ctrl+C to stop.");
    }
}