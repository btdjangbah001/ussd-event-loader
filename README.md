# USSD Event Loader

A Spring Boot application that ingests Call Detail Record (CDR) log files, validates records, and stores them in PostgreSQL.

## Setup & Run

### Prerequisites

- Java 25+
- PostgreSQL 15+
- Maven 3.6+ (or use `mvnw`)

### Quick Start

1. **Create PostgreSQL database:**
   ```bash
   createdb ussd
   ```

2. **Set environment variables:**
   ```bash
   export DB_URL=jdbc:postgresql://localhost:5432/ussd
   export DB_USERNAME=postgres
   export DB_PASSWORD=postgres
   export FILE_INBOUND_PATH=/tmp/ussd/inbound
   export FILE_PROCESSED_PATH=/tmp/ussd/processed
   ```

3. **Build and run:**
   ```bash
   ./mvnw clean spring-boot:run
   ```

4. **Place CDR files:**
   ```bash
   cp your-cdr-file.log /tmp/ussd/inbound/
   ```

The app scans the inbound directory every 60 seconds, parses and validates records, stores them in the database, and moves processed files to the archive directory.

### File Format

Pipe-delimited records with 33 fields:
```
recordDate|lSpc|lSsn|lRi|lGtI|lGtDigits|rSpc|rSsn|rRi|rGtI|rGtDigits|serviceCode|orNature|orPlan|orDigits|deNature|dePlan|deDigits|isdnNature|isdnPlan|msisdn|vlrNature|vlrPlan|vlrDigits|imsi|status|type|tstamp|localDialogId|remoteDialogId|dialogDuration|ussdString|externalId
```


