package com.assessment.ussd.loader.ussdeventloader.service;

import com.assessment.ussd.loader.ussdeventloader.domain.CallDetailRecord;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UssdParserServiceTest {

    private final UssdParserService parserService = new UssdParserService();

    @Test
    void parseLine_whenValid33Fields_mapsRecord() {
        String line = String.join("|",
                "2023-08-18 10:10:10.123", "10", "11", "12", "13", "123456",
                "20", "21", "22", "23", "654321", "SC001", "30", "31", "0712345678",
                "40", "41", "0723456789", "50", "51", "254700000001", "60", "61", "0734567890",
                "123456789012345", "OK", "REQUEST", "2023-08-18 10:10:11,456", "101", "202", "5",
                "*123#", "EXT-001");

        CallDetailRecord record = parserService.parseLine(line);

        assertThat(record).isNotNull();
        assertThat(record.getLSpc()).isEqualTo(10);
        assertThat(record.getMsisdn()).isEqualTo("254700000001");
        assertThat(record.getStatus()).isEqualTo("OK");
        assertThat(record.getType()).isEqualTo("REQUEST");
        assertThat(record.getLocalDialogId()).isEqualTo(101L);
        assertThat(record.getDialogDuration()).isEqualTo(5L);
        assertThat(record.getExternalId()).isEqualTo("EXT-001");
        assertThat(record.getRecordDate()).isNotNull();
        assertThat(record.getTstamp()).isNotNull();
    }

    @Test
    void parseLine_whenBlankOrNull_returnsNull() {
        assertThat(parserService.parseLine(null)).isNull();
        assertThat(parserService.parseLine("   ")).isNull();
    }

    @Test
    void parseLine_whenInsufficientFields_returnsNull() {
        String tooShort = "a|b|c";

        CallDetailRecord record = parserService.parseLine(tooShort);

        assertThat(record).isNull();
    }

    @Test
    void parseLine_whenInvalidNumbersAndDates_setsThemToNull() {
        String line = String.join("|",
                "not-a-date", "x", "", "bad", "13", "123456",
                "20", "21", "22", "bad", "654321", "SC001", "30", "31", "0712345678",
                "40", "41", "0723456789", "50", "51", "254700000001", "60", "61", "0734567890",
                "123456789012345", "OK", "REQUEST", "not-a-date", "abc", "202", "bad",
                "*123#", "EXT-002");

        CallDetailRecord record = parserService.parseLine(line);

        assertThat(record).isNotNull();
        assertThat(record.getRecordDate()).isNull();
        assertThat(record.getLSpc()).isNull();
        assertThat(record.getLSsn()).isNull();
        assertThat(record.getTstamp()).isNull();
        assertThat(record.getLocalDialogId()).isNull();
        assertThat(record.getDialogDuration()).isNull();
    }

    @Test
    void parseLine_whenTextFieldsAreWhitespace_trimsAndConvertsEmptyToNull() {
        String line = String.join("|",
                "2023-08-18 10:10:10", "10", "11", "12", "13", "   ",
                "20", "21", "22", "23", " 654321 ", " SC001 ", "30", "31", "0712345678",
                "40", "41", "0723456789", "50", "51", " 254700000001 ", "60", "61", "0734567890",
                "123456789012345", " OK ", " REQUEST ", "2023-08-18 10:10:11", "101", "202", "5",
                "   ", " EXT-003 ");

        CallDetailRecord record = parserService.parseLine(line);

        assertThat(record).isNotNull();
        assertThat(record.getLGtDigits()).isNull();
        assertThat(record.getRGtDigits()).isEqualTo("654321");
        assertThat(record.getServiceCode()).isEqualTo("SC001");
        assertThat(record.getMsisdn()).isEqualTo("254700000001");
        assertThat(record.getStatus()).isEqualTo("OK");
        assertThat(record.getType()).isEqualTo("REQUEST");
        assertThat(record.getUssdString()).isNull();
        assertThat(record.getExternalId()).isEqualTo("EXT-003");
    }
}
