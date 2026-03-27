package com.assessment.ussd.loader.ussdeventloader.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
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
        log.info("Scanning directory: {}", inboundPath);

        Path inputDir = Paths.get(inboundPath);
        Path archiveDir = Paths.get(processedPath);

        try {
            if (!Files.exists(inputDir)) Files.createDirectories(inputDir);
            if (!Files.exists(archiveDir)) Files.createDirectories(archiveDir);
        } catch (IOException e) {
            log.error("Could not create directories: {}", e.getMessage());
            return;
        }

        try (Stream<Path> files = Files.list(inputDir)) {
            files.filter(Files::isRegularFile)
                    .forEach(filePath -> {
                        log.info("Detected new file: {}", filePath.getFileName());

                        processorService.processFile(filePath);

                        archiveFile(filePath, archiveDir);
                    });
        } catch (IOException e) {
            log.error("Error reading inbound directory: {}", e.getMessage());
        }
    }

    private void archiveFile(Path source, Path targetDir) {
        try {
            Path target = targetDir.resolve(source.getFileName());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Moved file to archive: {}", target);
        } catch (IOException e) {
            log.error("Failed to archive file {}: {}", source.getFileName(), e.getMessage());
        }
    }
}
