package org.example.database.filler;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.*;


/**
 * Pamti upisane PK redove za svaku tabelu.
 * Podrzava jednostavni PK (jedna kolona) i kompozitni PK (vise kolona).
 *
 * Struktura:  tableName -> lista redova, svaki red = lista PK vrijednosti
 *
 * Jednostavni PK:  "student" -> [[1], [2], [3], ...]
 * Kompozitni PK:   "ispit"   -> [[5,3], [2,7], ...]
 */
public class FKCache {

    private final Map<String, List<List<Object>>> cache = new ConcurrentHashMap<>();
    private final Random random = new Random();
    private final Map<String, List<String>> pkColumnOrder = new ConcurrentHashMap<>();

    public synchronized void setPkColumnOrder(String tableName, List<String> columnNames) {
        pkColumnOrder.put(tableName, columnNames);
    }

    public List<String> getPkColumnOrder(String tableName) {
        return pkColumnOrder.getOrDefault(tableName, Collections.emptyList());
    }

    /** Dodaje jedan red PK vrijednosti. */
    public synchronized void addRow(String tableName, List<Object> pkRow) {
        cache.computeIfAbsent(tableName, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(pkRow);
    }

    /** Dodaje vise redova PK vrijednosti. */
    public synchronized void addRows(String tableName, List<List<Object>> pkRows) {
        cache.computeIfAbsent(tableName, k -> Collections.synchronizedList(new ArrayList<>()))
                .addAll(pkRows);
    }

    /** Pomocna metoda za jednostavni PK — dodaje jednu vrijednost. */
    public synchronized void addKey(String tableName, Object pkValue) {
        addRow(tableName, Collections.singletonList(pkValue));
    }

    /** Pomocna metoda — dodaje listu jednostavnih PK vrijednosti. */
    public synchronized void addKeys(String tableName, List<Object> pkValues) {
        List<List<Object>> rows = new ArrayList<>();
        for (Object val : pkValues) rows.add(Collections.singletonList(val));
        addRows(tableName, rows);
    }

    /**
     * Vraca random red PK vrijednosti.
     * Jednostavni PK: [1]
     * Kompozitni PK:  [5, 3]
     */
    public List<Object> getRandomRow(String tableName) {
        List<List<Object>> rows = cache.get(tableName);
        if (rows == null || rows.isEmpty()) {
            throw new IllegalStateException(
                    "Nema PK vrijednosti za tabelu '" + tableName + "'. " +
                            "Provjeri redosljed punjenja.");
        }
        return rows.get(random.nextInt(rows.size()));
    }

    /** Vraca random pojedinacnu vrijednost — samo za jednostavni PK. */
    public Object getRandomKey(String tableName) {
        return getRandomRow(tableName).get(0);
    }

    public boolean hasKeys(String tableName) {
        List<List<Object>> rows = cache.get(tableName);
        return rows != null && !rows.isEmpty();
    }

    public int keyCount(String tableName) {
        List<List<Object>> rows = cache.get(tableName);
        return rows == null ? 0 : rows.size();
    }
}