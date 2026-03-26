package com.assessment.ussd.loader.ussdeventloader.service;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import com.assessment.ussd.loader.ussdeventloader.domain.CdrLog;
import com.assessment.ussd.loader.ussdeventloader.repository.CallDetailRecordRepository;
import com.assessment.ussd.loader.ussdeventloader.repository.CdrLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileProcessorService {

    private final UssdParserService parserService;
    private final CallDetailRecordRepository recordRepository;
    private final CdrLogRepository logRepository;

    @Transactional
    public void processFile(Path filePath) {
        String fileName = filePath.getFileName().toString();
        LocalDateTime startTime = LocalDateTime.now();

        CdrLog controlLog = CdrLog.builder()
                .fileName(fileName)
                .uploadStartTime(startTime)
                .successCount(0)
                .failureCount(0)
                .build();
        controlLog = logRepository.save(controlLog);

        int success = 0;
        int failure = 0;
        List<CallDetailRecord> batch = new ArrayList<>();

        try (Stream<String> lines = Files.lines(filePath)) {
            for (String line : (Iterable<String>) lines::iterator) {
                try {
                    CallDetailRecord record = parserService.parseLine(line);
                    if (record != null) {
                        batch.add(record);
                        success++;
                    } else {
                        failure++;
                    }
                } catch (Exception e) {
                    failure++;
                    log.error("Error parsing line in file {}: {}", fileName, e.getMessage());
                }

                if (batch.size() >= 50) {
                    recordRepository.saveAll(batch);
                    batch.clear();
                }
            }

            if (!batch.isEmpty()) {
                recordRepository.saveAll(batch);
            }

        } catch (IOException e) {
            log.error("Could not read file {}: {}", fileName, e.getMessage());
        }

        controlLog.setUploadEndTime(LocalDateTime.now());
        controlLog.setSuccessCount(success);
        controlLog.setFailureCount(failure);
        logRepository.save(controlLog);

        log.info("Finished processing {}. Success: {}, Failed: {}", fileName, success, failure);
    }
}
