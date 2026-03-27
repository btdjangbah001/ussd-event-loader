package com.assessment.ussd.loader.ussdeventloader.service;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import com.assessment.ussd.loader.ussdeventloader.domain.CdrLog;
import com.assessment.ussd.loader.ussdeventloader.repository.CallDetailRecordRepository;
import com.assessment.ussd.loader.ussdeventloader.repository.CdrLogRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

@Service
@Slf4j
@RequiredArgsConstructor
public class FileProcessorService {

    @Value("${spring.jpa.properties.hibernate.jdbc.batch_size}")
    private int BATCH_SIZE;
    private static final int MAX_VALIDATION_DETAILS = 3;

    private final UssdParserService parserService;
    private final CallDetailRecordRepository recordRepository;
    private final CdrLogRepository logRepository;
    private final Validator validator;
    private final PlatformTransactionManager transactionManager;

    public void processFile(Path filePath) {
        Instant startedAt = Instant.now();
        String fileName = filePath.getFileName().toString();
        LocalDateTime startTime = LocalDateTime.now();
        log.info("Started processing file. fileName={}, batchSize={}", fileName, BATCH_SIZE);

        CdrLog controlLog = CdrLog.builder()
                .fileName(fileName)
                .uploadStartTime(startTime)
                .successCount(0)
                .failureCount(0)
                .build();
        controlLog = logRepository.save(controlLog);

        int success = 0;
        int failure = 0;
        long totalLines = 0;
        List<CallDetailRecord> batch = new ArrayList<>();

        try (Stream<String> lines = Files.lines(filePath)) {
            for (String line : (Iterable<String>) lines::iterator) {
                totalLines++;
                try {
                    CallDetailRecord record = parserService.parseLine(line);
                    if (record != null && isValid(record, fileName, totalLines)) {
                        batch.add(record);
                    } else {
                        log.warn("Skipping invalid or unparsable record. fileName={}, lineNumber={}", fileName, totalLines);
                        failure++;
                    }
                } catch (Exception e) {
                    failure++;
                    log.error("Unhandled exception while parsing record. fileName={}, lineNumber={}", fileName, totalLines, e);
                }

                if (batch.size() >= BATCH_SIZE) {
                    log.debug("Flushing batch. fileName={}, lineNumber={}, batchSize={}", fileName, totalLines, batch.size());
                    BatchResult batchResult = persistBatchWithIsolation(batch, fileName, totalLines);
                    success += batchResult.successCount();
                    failure += batchResult.failureCount();
                    batch.clear();
                }
            }

            if (!batch.isEmpty()) {
                log.debug("Flushing final batch. fileName={}, totalLines={}, batchSize={}", fileName, totalLines, batch.size());
                BatchResult batchResult = persistBatchWithIsolation(batch, fileName, totalLines);
                success += batchResult.successCount();
                failure += batchResult.failureCount();
            }

        } catch (IOException e) {
            log.error("Could not read file. fileName={}", fileName, e);
        }

        controlLog.setUploadEndTime(LocalDateTime.now());
        controlLog.setSuccessCount(success);
        controlLog.setFailureCount(failure);
        logRepository.save(controlLog);

        log.info("Finished processing file. fileName={}, totalLines={}, success={}, failed={}, durationMs={}",
                fileName,
                totalLines,
                success,
                failure,
                Duration.between(startedAt, Instant.now()).toMillis());
    }

    private boolean isValid(CallDetailRecord record, String fileName, long lineNumber) {
        Set<ConstraintViolation<CallDetailRecord>> violations = validator.validate(record);
        if (violations.isEmpty()) {
            return true;
        }

        String details = violations.stream()
                .limit(MAX_VALIDATION_DETAILS)
                .map(v -> v.getPropertyPath() + " " + v.getMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("unknown validation error");
        log.warn("Validation failed. fileName={}, lineNumber={}, externalId={}, violations={}, details={}",
                fileName,
                lineNumber,
                record.getExternalId(),
                violations.size(),
                details);
        if (violations.size() > MAX_VALIDATION_DETAILS) {
            log.debug("Validation details truncated. fileName={}, lineNumber={}, totalViolations={}", fileName, lineNumber, violations.size());
        }
        return false;
    }

    private BatchResult persistBatchWithIsolation(List<CallDetailRecord> batch, String fileName, long lineNumber) {
        try {
            persistInNewTransaction(batch);
            log.debug("Batch persisted successfully. fileName={}, lineNumber={}, batchSize={}", fileName, lineNumber, batch.size());
            return new BatchResult(batch.size(), 0);
        } catch (Exception batchException) {
            log.warn("Batch save failed; retrying records individually. fileName={}, lineNumber={}, batchSize={}, causeType={}, causeMessage={}",
                    fileName,
                    lineNumber,
                    batch.size(),
                    batchException.getClass().getSimpleName(),
                    batchException.getMessage());
            log.debug("Batch persistence exception stack. fileName={}, lineNumber={}, batchSize={}", fileName, lineNumber, batch.size(), batchException);

            int success = 0;
            int failure = 0;
            for (CallDetailRecord record : batch) {
                if (persistSingle(record, fileName, lineNumber)) {
                    success++;
                } else {
                    failure++;
                }
            }
            log.info("Finished isolated retry for failed batch. fileName={}, lineNumber={}, recovered={}, failed={}",
                    fileName,
                    lineNumber,
                    success,
                    failure);
            return new BatchResult(success, failure);
        }
    }

    private boolean persistSingle(CallDetailRecord record, String fileName, long lineNumber) {
        try {
            persistInNewTransaction(List.of(record));
            log.debug("Single record persisted in isolation. fileName={}, lineNumber={}, externalId={}", fileName, lineNumber, record.getExternalId());
            return true;
        } catch (Exception e) {
            log.warn("Record save failed during isolated retry. fileName={}, lineNumber={}, externalId={}, causeType={}, causeMessage={}",
                    fileName,
                    lineNumber,
                    record.getExternalId(),
                    e.getClass().getSimpleName(),
                    e.getMessage());
            log.debug("Single record persistence exception stack. fileName={}, lineNumber={}, externalId={}", fileName, lineNumber, record.getExternalId(), e);
            return false;
        }
    }

    private void persistInNewTransaction(List<CallDetailRecord> records) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        template.executeWithoutResult(status -> {
            recordRepository.saveAll(records);
            status.flush();
        });
    }

    private record BatchResult(int successCount, int failureCount) {
    }
}
