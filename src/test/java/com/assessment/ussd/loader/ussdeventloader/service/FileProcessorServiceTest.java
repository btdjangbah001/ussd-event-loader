package com.assessment.ussd.loader.ussdeventloader.service;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import com.assessment.ussd.loader.ussdeventloader.domain.CdrLog;
import com.assessment.ussd.loader.ussdeventloader.repository.CallDetailRecordRepository;
import com.assessment.ussd.loader.ussdeventloader.repository.CdrLogRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FileProcessorServiceTest {

    private UssdParserService parserService;
    private CallDetailRecordRepository recordRepository;
    private CdrLogRepository logRepository;
    private Validator validator;
    private FileProcessorService service;

    @BeforeEach
    void setUp() {
        parserService = mock(UssdParserService.class);
        recordRepository = mock(CallDetailRecordRepository.class);
        logRepository = mock(CdrLogRepository.class);
        validator = mock(Validator.class);
        PlatformTransactionManager transactionManager = mock(PlatformTransactionManager.class);

        when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        doNothing().when(transactionManager).commit(any());
        doNothing().when(transactionManager).rollback(any());

        service = new FileProcessorService(parserService, recordRepository, logRepository, validator, transactionManager);
        ReflectionTestUtils.setField(service, "BATCH_SIZE", 2);
        when(logRepository.save(any(CdrLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void processFile_whenAllRecordsValid_persistsInBatchesAndUpdatesLog(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("cdr.log");
        Files.write(file, List.of("line1", "line2", "line3"));

        CallDetailRecord r1 = record("EXT-1");
        CallDetailRecord r2 = record("EXT-2");
        CallDetailRecord r3 = record("EXT-3");
        when(parserService.parseLine(any())).thenReturn(r1, r2, r3);
        when(validator.validate(any(CallDetailRecord.class))).thenReturn(Set.of());

        List<List<CallDetailRecord>> persistedBatches = new ArrayList<>();
        doAnswer(invocation -> {
            List<CallDetailRecord> records = invocation.getArgument(0);
            persistedBatches.add(List.copyOf(records));
            return records;
        }).when(recordRepository).saveAll(any());

        service.processFile(file);

        verify(recordRepository, times(2)).saveAll(any());
        assertThat(persistedBatches).hasSize(2);
        assertThat(persistedBatches.get(0)).hasSize(2);
        assertThat(persistedBatches.get(1)).hasSize(1);

        ArgumentCaptor<CdrLog> logCaptor = ArgumentCaptor.forClass(CdrLog.class);
        verify(logRepository, times(2)).save(logCaptor.capture());
        CdrLog finalLog = logCaptor.getAllValues().get(1);
        assertThat(finalLog.getFileName()).isEqualTo("cdr.log");
        assertThat(finalLog.getSuccessCount()).isEqualTo(3);
        assertThat(finalLog.getFailureCount()).isEqualTo(0);
        assertThat(finalLog.getUploadEndTime()).isNotNull();
    }

    @Test
    void processFile_whenParserReturnsNullAndValidationFails_countsFailures(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("cdr.log");
        Files.write(file, List.of("line1", "line2", "line3"));

        CallDetailRecord valid = record("EXT-OK");
        CallDetailRecord invalid = record("EXT-BAD");
        @SuppressWarnings("unchecked")
        ConstraintViolation<CallDetailRecord> violation = mock(ConstraintViolation.class);
        when(parserService.parseLine(any())).thenReturn(valid, null, invalid);
        when(validator.validate(valid)).thenReturn(Set.of());
        when(validator.validate(invalid)).thenReturn(Set.of(violation));

        service.processFile(file);

        verify(recordRepository, times(1)).saveAll(any());

        ArgumentCaptor<CdrLog> logCaptor = ArgumentCaptor.forClass(CdrLog.class);
        verify(logRepository, times(2)).save(logCaptor.capture());
        CdrLog finalLog = logCaptor.getAllValues().get(1);
        assertThat(finalLog.getSuccessCount()).isEqualTo(1);
        assertThat(finalLog.getFailureCount()).isEqualTo(2);
    }

    @Test
    void processFile_whenParserThrowsException_continuesProcessing(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("cdr.log");
        Files.write(file, List.of("line1", "line2"));

        CallDetailRecord valid = record("EXT-OK");
        when(parserService.parseLine("line1")).thenThrow(new IllegalStateException("boom"));
        when(parserService.parseLine("line2")).thenReturn(valid);
        when(validator.validate(valid)).thenReturn(Set.of());

        service.processFile(file);

        verify(recordRepository, times(1)).saveAll(any());
        ArgumentCaptor<CdrLog> logCaptor = ArgumentCaptor.forClass(CdrLog.class);
        verify(logRepository, times(2)).save(logCaptor.capture());
        CdrLog finalLog = logCaptor.getAllValues().get(1);
        assertThat(finalLog.getSuccessCount()).isEqualTo(1);
        assertThat(finalLog.getFailureCount()).isEqualTo(1);
    }

    @Test
    void processFile_whenBatchSaveFails_retriesSingleRecords(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("cdr.log");
        Files.write(file, List.of("line1", "line2"));

        CallDetailRecord r1 = record("EXT-1");
        CallDetailRecord r2 = record("EXT-2");
        when(parserService.parseLine(any())).thenReturn(r1, r2);
        when(validator.validate(any(CallDetailRecord.class))).thenReturn(Set.of());

        doAnswer(invocation -> {
            List<CallDetailRecord> records = invocation.getArgument(0);
            if (records.size() > 1) {
                throw new RuntimeException("batch failure");
            }
            if ("EXT-2".equals(records.getFirst().getExternalId())) {
                throw new DataIntegrityViolationException("duplicate external id");
            }
            return records;
        }).when(recordRepository).saveAll(any());

        service.processFile(file);

        verify(recordRepository, times(3)).saveAll(any());
        ArgumentCaptor<CdrLog> logCaptor = ArgumentCaptor.forClass(CdrLog.class);
        verify(logRepository, times(2)).save(logCaptor.capture());
        CdrLog finalLog = logCaptor.getAllValues().get(1);
        assertThat(finalLog.getSuccessCount()).isEqualTo(1);
        assertThat(finalLog.getFailureCount()).isEqualTo(1);
    }

    @Test
    void processFile_whenFileReadFails_finishesWithZeroCounts() {
        Path missingFile = Path.of("/tmp/does-not-exist-" + System.nanoTime() + ".log");

        service.processFile(missingFile);

        verify(recordRepository, times(0)).saveAll(any());
        ArgumentCaptor<CdrLog> logCaptor = ArgumentCaptor.forClass(CdrLog.class);
        verify(logRepository, times(2)).save(logCaptor.capture());
        CdrLog finalLog = logCaptor.getAllValues().get(1);
        assertThat(finalLog.getSuccessCount()).isEqualTo(0);
        assertThat(finalLog.getFailureCount()).isEqualTo(0);
    }

    private CallDetailRecord record(String externalId) {
        return CallDetailRecord.builder()
                .recordDate(LocalDateTime.now())
                .status("OK")
                .type("REQUEST")
                .externalId(externalId)
                .build();
    }
}


