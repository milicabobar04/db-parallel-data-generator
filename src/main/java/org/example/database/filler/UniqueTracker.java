package org.example.database.filler;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prati već upisane vrijednosti za UNIQUE kolone.
 * Struktura: tableName -> columnName -> set upisanih vrijednosti
 */
public class UniqueTracker {

    private final Map<String, Map<String, Set<Object>>> used = new ConcurrentHashMap<>();

    /**
     * Provjeri da li je vrijednost već upisana za datu kolonu.
     */
    public boolean isUsed(String table, String column, Object value) {
        Map<String, Set<Object>> colMap = used.get(table);
        if (colMap == null) return false;
        Set<Object> values = colMap.get(column);
        return values != null && values.contains(value);
    }

    /**
     * Označi vrijednost kao upisanu.
     */
    public void markUsed(String table, String column, Object value) {
        used.computeIfAbsent(table, t -> new ConcurrentHashMap<>())
                .computeIfAbsent(column, c -> Collections.synchronizedSet(new HashSet<>()))
                .add(value);
    }

    /**
     * Koliko unique vrijednosti je upisano za datu kolonu.
     */
    public int countUsed(String table, String column) {
        Map<String, Set<Object>> colMap = used.get(table);
        if (colMap == null) return 0;
        Set<Object> values = colMap.get(column);
        return values == null ? 0 : values.size();
    }
}
