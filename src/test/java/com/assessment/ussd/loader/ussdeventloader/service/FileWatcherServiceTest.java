package com.assessment.ussd.loader.ussdeventloader.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class FileWatcherServiceTest {

    @Test
    void watchDirectory_whenFilesExist_processesAndArchivesFiles(@TempDir Path tempDir) throws Exception {
        Path inbound = tempDir.resolve("inbound");
        Path processed = tempDir.resolve("processed");
        Files.createDirectories(inbound);
        Files.createDirectories(processed);

        Path file = inbound.resolve("cdr.log");
        Files.writeString(file, "line1");

        FileProcessorService processorService = mock(FileProcessorService.class);
        FileWatcherService watcherService = watcher(processorService, inbound, processed);

        watcherService.watchDirectory();

        verify(processorService, times(1)).processFile(file);
        assertThat(Files.exists(file)).isFalse();
        assertThat(Files.exists(processed.resolve("cdr.log"))).isTrue();
    }

    @Test
    void watchDirectory_whenProcessorThrows_continuesWithOtherFiles(@TempDir Path tempDir) throws Exception {
        Path inbound = tempDir.resolve("inbound");
        Path processed = tempDir.resolve("processed");
        Files.createDirectories(inbound);
        Files.createDirectories(processed);

        Path badFile = inbound.resolve("a.log");
        Path goodFile = inbound.resolve("b.log");
        Files.writeString(badFile, "line1");
        Files.writeString(goodFile, "line2");

        FileProcessorService processorService = mock(FileProcessorService.class);
        doAnswer(invocation -> {
            Path filePath = invocation.getArgument(0);
            if (filePath.getFileName().toString().equals("a.log")) {
                throw new IllegalStateException("boom");
            }
            return null;
        }).when(processorService).processFile(org.mockito.ArgumentMatchers.any(Path.class));

        FileWatcherService watcherService = watcher(processorService, inbound, processed);

        watcherService.watchDirectory();

        verify(processorService, times(2)).processFile(org.mockito.ArgumentMatchers.any(Path.class));
        assertThat(Files.exists(inbound.resolve("a.log"))).isTrue();
        assertThat(Files.exists(processed.resolve("a.log"))).isFalse();
        assertThat(Files.exists(inbound.resolve("b.log"))).isFalse();
        assertThat(Files.exists(processed.resolve("b.log"))).isTrue();
    }

    @Test
    void watchDirectory_whenArchiveTargetInvalid_keepsSourceFile(@TempDir Path tempDir) throws Exception {
        Path inbound = tempDir.resolve("inbound");
        Files.createDirectories(inbound);
        Path processedAsFile = tempDir.resolve("processed-file");
        Files.writeString(processedAsFile, "not-a-directory");

        Path file = inbound.resolve("cdr.log");
        Files.writeString(file, "line1");

        FileProcessorService processorService = mock(FileProcessorService.class);
        FileWatcherService watcherService = watcher(processorService, inbound, processedAsFile);

        watcherService.watchDirectory();

        verify(processorService, times(1)).processFile(file);
        assertThat(Files.exists(file)).isTrue();
    }

    @Test
    void watchDirectory_whenInboundMissing_createsDirectories(@TempDir Path tempDir) {
        Path inbound = tempDir.resolve("new-inbound");
        Path processed = tempDir.resolve("new-processed");

        FileProcessorService processorService = mock(FileProcessorService.class);
        FileWatcherService watcherService = watcher(processorService, inbound, processed);

        watcherService.watchDirectory();

        assertThat(Files.exists(inbound)).isTrue();
        assertThat(Files.exists(processed)).isTrue();
    }

    private FileWatcherService watcher(FileProcessorService processorService, Path inbound, Path processed) {
        FileWatcherService watcherService = new FileWatcherService(processorService);
        ReflectionTestUtils.setField(watcherService, "inboundPath", inbound.toString());
        ReflectionTestUtils.setField(watcherService, "processedPath", processed.toString());
        return watcherService;
    }
}

