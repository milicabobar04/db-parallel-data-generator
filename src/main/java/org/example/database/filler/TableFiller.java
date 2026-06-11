package org.example.database.filler;

import org.example.database.schema.ColumnInfo;
import org.example.database.schema.TableInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.sql.*;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import java.util.*;
import java.util.*;
import java.util.UUID;

/**
 * Puni jednu tabelu koristeći Hibernate Session.save() sa Map entitetima.
 */

public class TableFiller {

    private static final Logger log        = LoggerFactory.getLogger(TableFiller.class);
    private static final int    BATCH_SIZE = 50; // nakon 50 redova salje upit bazi
    private static final int    MAX_UNIQUE_ATTEMPTS = 100; // 100 puta pokusa naci uniqie vrijednost

    private final SessionFactory sessionFactory;
    private final TableInfo       tableInfo;
    private final int             rowCount;
    private final DataGenerator   dataGenerator;
    private final FKCache         fkCache;
    private final UniqueTracker   uniqueTracker;

    public TableFiller(SessionFactory sessionFactory, TableInfo tableInfo,
                       int rowCount, FKCache fkCache, UniqueTracker uniqueTracker) {
        this.sessionFactory = sessionFactory;
        this.tableInfo      = tableInfo;
        this.rowCount       = rowCount;
        this.dataGenerator  = new DataGenerator();
        this.fkCache        = fkCache;
        this.uniqueTracker  = uniqueTracker;
    }

    public FillResult fill() {
        String        tableName = tableInfo.getName();
        LocalDateTime startTime = LocalDateTime.now();

        log.info("[{}] Početak punjenja — {} redova", tableName, rowCount);
        System.out.printf("   [%s] Početak: %s%n", tableName, startTime);

        try (Session session = sessionFactory.openSession()) {
            session.beginTransaction(); // grupise vise sql operacija zajedno

            List<List<Object>> generatedPkRows = new ArrayList<>();
            boolean isJunction = tableInfo.isJunctionTable();

            for (int i = 0; i < rowCount; i++) {
                Map<String, Object> row = buildRow(i + 1);

                if (isJunction) {
                    Map<String, Object> compId = buildCompositeId(row);
                    row.put("_compId", compId);
                }

                Object generatedId = session.save(tableName, row);

                tableInfo.getPkColumns().stream()
                        .filter(c -> c.isAutoIncrement() && !c.isForeignKey())
                        .findFirst()
                        .ifPresent(col -> row.put(col.getName(), generatedId));

                generatedPkRows.add(extractPkRow(row, i + 1));

                if ((i + 1) % BATCH_SIZE == 0) {
                    session.flush();
                    session.clear();
                    if ((i + 1) % 5000 == 0) {
                        log.info("[{}] Upisano {}/{} redova...", tableName, i + 1, rowCount);
                    }
                }
            }

            session.flush();
            session.getTransaction().commit();

            fkCache.addRows(tableName, generatedPkRows);
            log.info("[{}] Sacuvano {} PK redova u cache", tableName, generatedPkRows.size());

            fkCache.setPkColumnOrder(tableName,
                    tableInfo.getPkColumns().stream()
                            .map(ColumnInfo::getName)
                            .toList());

            LocalDateTime endTime  = LocalDateTime.now();
            Duration      duration = Duration.between(startTime, endTime);

            log.info("[{}] ✔ Završeno za {}ms", tableName, duration.toMillis());
            System.out.printf("  ✔ [%s] Kraj: %s — trajanje: %dms%n",
                    tableName, endTime, duration.toMillis());

            return new FillResult(tableName, rowCount, startTime, endTime, true, null);

        } catch (Exception e) {
            log.error("[{}] ✘ Greška: {}", tableName, e.getMessage(), e);
            System.out.printf("  ✘ [%s] Greška: %s%n", tableName, e.getMessage());
            return new FillResult(tableName, 0, startTime, LocalDateTime.now(), false, e.getMessage());
        }
    }

    // ── Gradnja reda ─────────────────────────────────────────────────────

    private Map<String, Object> buildRow(int rowIndex) {
        Map<String, Object> row = new HashMap<>();
        String tableName = tableInfo.getName();

        if (tableInfo.isJunctionTable()) {
            return buildJunctionRow(tableName);
        }

        for (ColumnInfo col : tableInfo.getColumns()) {
            if (col.isPrimaryKey() && col.isAutoIncrement() && !col.isForeignKey()) {
                continue;
            }

            Object value;

            if (col.isForeignKey()) {
                List<Object> pkRow = fkCache.getRandomRow(col.getReferencedTable());
                value = resolveFkValue(col, pkRow);

            } else if (col.isPrimaryKey() && !col.isAutoIncrement()) {
                value = generateManualPkValue(col, rowIndex);

            } else if (col.isUnique()) {
                value = generateUniqueValue(col, tableName);

            } else {
                value = dataGenerator.generateValue(col);
            }

            row.put(col.getName(), value);
        }

        return row;
    }

    /**
     * Generise vrijednost koja još nije upisana u UNIQUE kolonu.
     * Baca iznimku ako ne uspije u MAX_UNIQUE_ATTEMPTS pokušaja.
     */
    private Object generateUniqueValue(ColumnInfo col, String tableName) {
        for (int attempt = 1; attempt <= MAX_UNIQUE_ATTEMPTS; attempt++) {
            Object value = dataGenerator.generateValue(col);
            if (!uniqueTracker.isUsed(tableName, col.getName(), value)) {
                uniqueTracker.markUsed(tableName, col.getName(), value);
                return value;
            }
            log.debug("[{}] Kolizija na koloni '{}', pokušaj {}/{}",
                    tableName, col.getName(), attempt, MAX_UNIQUE_ATTEMPTS);
        }
        throw new IllegalStateException(String.format(
                "[%s] Ne mogu generisati unique vrijednost za kolonu '%s' nakon %d pokušaja. " +
                        "Povećaj raznolikost podataka u DataGenerator ili smanji rowCount.",
                tableName, col.getName(), MAX_UNIQUE_ATTEMPTS));
    }

    private Object generateManualPkValue(ColumnInfo col, int rowIndex) {
        String type = col.getDataType().toUpperCase();
        return switch (type) {
            case "INT", "INTEGER", "INT4", "SMALLINT",
                 "INT2", "TINYINT", "BIGINT", "INT8"  -> rowIndex;
            case "UUID"                                -> UUID.randomUUID().toString();
            case "VARCHAR", "VARCHAR2", "NVARCHAR"     -> UUID.randomUUID().toString();
            case "CHAR", "NCHAR", "BPCHAR"             -> String.valueOf(rowIndex);
            default                                    -> rowIndex;
        };
    }

    private Map<String, Object> buildCompositeId(Map<String, Object> row) {
        Map<String, Object> compId = new HashMap<>();
        for (ColumnInfo pkCol : tableInfo.getPkColumns()) {
            compId.put(pkCol.getName(), row.get(pkCol.getName()));
        }
        return compId;
    }

    private Object resolveFkValue(ColumnInfo fkCol, List<Object> pkRow) {
        if (pkRow.size() == 1) return pkRow.get(0);

        // pkRow[0] = prva PK kolona ref. tabele, pkRow[1] = druga, itd.
        // fkCol.getReferencedColumn() = naziv kolone u ref. tabeli
        // Potreban je redoslijed PK kolona referencirane tabele!
        List<String> refPkOrder = fkCache.getPkColumnOrder(fkCol.getReferencedTable());

        for (int i = 0; i < refPkOrder.size(); i++) {
            if (refPkOrder.get(i).equals(fkCol.getReferencedColumn())) {
                return pkRow.get(i);
            }
        }
        throw new IllegalStateException(
                "Ne mogu pronaći referenciran PK stupac: " + fkCol.getReferencedColumn());
    }

    private List<Object> extractPkRow(Map<String, Object> row, int rowIndex) {
        List<ColumnInfo> pkCols = tableInfo.getPkColumns();
        if (pkCols.isEmpty()) return List.of(rowIndex);
        List<Object> pkRow = new ArrayList<>();
        for (ColumnInfo pkCol : pkCols) {
            Object val = row.get(pkCol.getName());
            pkRow.add(val != null ? val : rowIndex);
        }
        return pkRow;
    }
    private Map<String, Object> buildJunctionRow(String tableName) {
        for (int attempt = 0; attempt < 1000; attempt++) {
            Map<String, Object> row = new HashMap<>();
            StringBuilder key = new StringBuilder();

            for (ColumnInfo col : tableInfo.getColumns()) {
                Object value;

                if (col.isForeignKey()) {
                    // FK (PK+FK) — uzmi iz cache-a i dodaj u composite key
                    List<Object> pkRow = fkCache.getRandomRow(col.getReferencedTable());
                    value = resolveFkValue(col, pkRow);
                    key.append(value).append("|");  // samo FK ide u unique key

                } else if (col.isUnique()) {
                    // Obična UNIQUE kolona
                    value = generateUniqueValue(col, tableName);

                } else if (col.isPrimaryKey() && !col.isForeignKey()) {
                // Čisti PK — generiši manualnu vrijednost i uvrsti u key
                value = generateManualPkValue(col, attempt);
                key.append(value).append("|");
                }else {
                    // Obična kolona — generiši normalno
                    value = dataGenerator.generateValue(col);
                }

                row.put(col.getName(), value);
            }

            // Provjeri samo kompozitni PK (FK kombinaciju)
            String compositeKey = key.toString();
            if (!uniqueTracker.isUsed(tableName, "_pk_", compositeKey)) {
                uniqueTracker.markUsed(tableName, "_pk_", compositeKey);
                return row;
            }
        }
        throw new IllegalStateException(
                "[" + tableName + "] Ne mogu generisati jedinstvenu PK kombinaciju nakon 1000 pokušaja.");
    }

    // ── FillResult ────────────────────────────────────────────────────────

    public static class FillResult {
        public final String        tableName;
        public final int           rowsInserted;
        public final LocalDateTime startTime;
        public final LocalDateTime endTime;
        public final boolean       success;
        public final String        errorMessage;

        public FillResult(String tableName, int rowsInserted,
                          LocalDateTime startTime, LocalDateTime endTime,
                          boolean success, String errorMessage) {
            this.tableName    = tableName;
            this.rowsInserted = rowsInserted;
            this.startTime    = startTime;
            this.endTime      = endTime;
            this.success      = success;
            this.errorMessage = errorMessage;
        }

        public long getDurationMs() {
            return Duration.between(startTime, endTime).toMillis();
        }
    }
}