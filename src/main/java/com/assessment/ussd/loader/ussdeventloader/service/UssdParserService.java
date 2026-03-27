package com.assessment.ussd.loader.ussdeventloader.service;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;

@Service
@Slf4j
public class UssdParserService {

    private static final DateTimeFormatter LOG_DATE_FORMAT = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .appendOptional(new DateTimeFormatterBuilder()
                    .appendFraction(ChronoField.MILLI_OF_SECOND, 3, 3, true)
                    .toFormatter())
            .appendOptional(new DateTimeFormatterBuilder()
                    .appendPattern(",SSS")
                    .toFormatter())
            .toFormatter();

    public CallDetailRecord parseLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            log.debug("Skipping blank input line during parsing");
            return null;
        }

        String[] fields = line.split("\\|", -1);
        if (fields.length < 33) {
            log.debug("Skipping malformed line due to insufficient fields. fieldsCount={}, expectedAtLeast=33", fields.length);
            return null;
        }

        return CallDetailRecord.builder()
                .recordDate(parseDateTime(fields[0]))
                .lSpc(parseInteger(fields[1]))
                .lSsn(parseInteger(fields[2]))
                .lRi(parseInteger(fields[3]))
                .lGtI(parseInteger(fields[4]))
                .lGtDigits(parseText(fields[5]))
                .rSpc(parseInteger(fields[6]))
                .rSsn(parseInteger(fields[7]))
                .rRi(parseInteger(fields[8]))
                .rGtI(parseInteger(fields[9]))
                .rGtDigits(parseText(fields[10]))
                .serviceCode(parseText(fields[11]))
                .orNature(parseInteger(fields[12]))
                .orPlan(parseInteger(fields[13]))
                .orDigits(parseText(fields[14]))
                .deNature(parseInteger(fields[15]))
                .dePlan(parseInteger(fields[16]))
                .deDigits(parseText(fields[17]))
                .isdnNature(parseInteger(fields[18]))
                .isdnPlan(parseInteger(fields[19]))
                .msisdn(parseText(fields[20]))
                .vlrNature(parseInteger(fields[21]))
                .vlrPlan(parseInteger(fields[22]))
                .vlrDigits(parseText(fields[23]))
                .imsi(parseText(fields[24]))
                .status(parseText(fields[25]))
                .type(parseText(fields[26]))
                .tstamp(parseDateTime(fields[27]))
                .localDialogId(parseLong(fields[28]))
                .remoteDialogId(parseLong(fields[29]))
                .dialogDuration(parseLong(fields[30]))
                .ussdString(parseText(fields[31]))
                .externalId(parseText(fields[32]))
                .build();
    }

    private String parseText(String val) {
        if (val == null) {
            return null;
        }

        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private LocalDateTime parseDateTime(String val) {
        try {
            return LocalDateTime.parse(val.trim(), LOG_DATE_FORMAT);
        } catch (Exception e) {
            if (val != null && !val.trim().isEmpty()) {
                log.debug("Unable to parse datetime value: {}", val);
            }
            return null;
        }
    }

    private Integer parseInteger(String val) {
        try {
            return (val == null || val.trim().isEmpty()) ? null : Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            log.debug("Unable to parse integer value: {}", val);
            return null;
        }
    }

    private Long parseLong(String val) {
        try {
            return (val == null || val.trim().isEmpty()) ? null : Long.parseLong(val.trim());
        } catch (NumberFormatException e) {
            log.debug("Unable to parse long value: {}", val);
            return null;
        }
    }
}