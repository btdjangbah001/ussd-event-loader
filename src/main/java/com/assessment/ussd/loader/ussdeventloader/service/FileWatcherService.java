package com.assessment.ussd.loader.ussdeventloader.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileWatcherService {

    private final FileProcessorService processorService;

    @Value("${file.inbound-path}")
    private String inboundPath;

    @Value("${file.processed-path}")
    private String processedPath;

    @Scheduled(fixedDelay = 60000)
    public void watchDirectory() {
        Instant scanStart = Instant.now();
        log.info("Starting inbound directory scan. inboundPath={}, processedPath={}", inboundPath, processedPath);

        Path inputDir = Paths.get(inboundPath);
        Path archiveDir = Paths.get(processedPath);

        try {
            if (!Files.exists(inputDir)) Files.createDirectories(inputDir);
            if (!Files.exists(archiveDir)) Files.createDirectories(archiveDir);
        } catch (IOException e) {
            log.error("Could not initialize inbound/archive directories. inboundPath={}, processedPath={}", inboundPath, processedPath, e);
            return;
        }

        try (Stream<Path> files = Files.list(inputDir)) {
            List<Path> filesToProcess = files.filter(Files::isRegularFile).toList();
            log.info("Scan complete. filesDetected={}", filesToProcess.size());

            if (filesToProcess.isEmpty()) {
                log.debug("No files to process in inbound path {}", inboundPath);
            }

            for (Path filePath : filesToProcess) {
                Instant fileStart = Instant.now();
                String fileName = filePath.getFileName().toString();
                try {
                    log.info("Detected file for processing. fileName={}", fileName);
                    processorService.processFile(filePath);
                    archiveFile(filePath, archiveDir);
                    log.info("Completed file pipeline. fileName={}, durationMs={}", fileName, Duration.between(fileStart, Instant.now()).toMillis());
                } catch (Exception e) {
                    log.error("Unexpected error during file pipeline. fileName={}", fileName, e);
                }
            }
        } catch (IOException e) {
            log.error("Failed to list inbound directory. inboundPath={}", inboundPath, e);
        }

        log.info("Finished inbound directory scan. durationMs={}", Duration.between(scanStart, Instant.now()).toMillis());
    }

    private void archiveFile(Path source, Path targetDir) {
        try {
            Path target = targetDir.resolve(source.getFileName());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Moved file to archive. fileName={}, target={}", source.getFileName(), target);
        } catch (IOException e) {
            log.error("Failed to archive file. fileName={}, targetDir={}", source.getFileName(), targetDir, e);
        }
    }
}
