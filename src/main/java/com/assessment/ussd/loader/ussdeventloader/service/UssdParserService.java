package com.assessment.ussd.loader.ussdeventloader.service;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class UssdParserService {

    private static final DateTimeFormatter LOG_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss,SSS");

    public CallDetailRecord parseLine(String line) {
        if (line == null || line.trim().isEmpty()) return null;

        String[] fields = line.split("\\|", -1);

        return CallDetailRecord.builder()
                .recordDate(parseDateTime(fields[0]))
                .lSpc(parseInteger(fields[1]))
                .lSsn(parseInteger(fields[2]))
                .lRi(parseInteger(fields[3]))
                .lGtI(parseInteger(fields[4]))
                .lGtDigits(fields[5])
                .rSpc(parseInteger(fields[6]))
                .rSsn(parseInteger(fields[7]))
                .rRi(parseInteger(fields[8]))
                .rGtI(parseInteger(fields[9]))
                .rGtDigits(fields[10])
                .serviceCode(fields[11])
                .orNature(parseInteger(fields[12]))
                .orPlan(parseInteger(fields[13]))
                .orDigits(fields[14])
                .deNature(parseInteger(fields[15]))
                .dePlan(parseInteger(fields[16]))
                .deDigits(fields[17])
                .isdnNature(parseInteger(fields[18]))
                .isdnPlan(parseInteger(fields[19]))
                .msisdn(fields[20])
                .vlrNature(parseInteger(fields[21]))
                .vlrPlan(parseInteger(fields[22]))
                .vlrDigits(fields[23])
                .imsi(fields[24])
                .status(fields[25])
                .type(fields[26])
                .tstamp(parseDateTime(fields[27]))
                .localDialogId(parseLong(fields[28]))
                .remoteDialogId(parseLong(fields[29]))
                .dialogDuration(parseLong(fields[30]))
                .ussdString(fields[31])
                .externalId(fields[32])
                .build();
    }

    private LocalDateTime parseDateTime(String val) {
        try {
            return LocalDateTime.parse(val.trim(), LOG_DATE_FORMAT);
        } catch (Exception e) {
            return null;
        }
    }

    private Integer parseInteger(String val) {
        try {
            return (val == null || val.trim().isEmpty()) ? null : Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long parseLong(String val) {
        try {
            return (val == null || val.trim().isEmpty()) ? null : Long.parseLong(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}