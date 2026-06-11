package org.example.database.graph;

import org.example.database.schema.TableInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.*;

/**
 * Gradi graf zavisnosti između tabela i grupira ih po nivoima.
 * Tabele na istom nivou mogu se puniti paralelno.
 */
public class DependencyGraph {

    private static final Logger log = LoggerFactory.getLogger(DependencyGraph.class);

    private final Map<String, TableInfo> tables;

    // lista nivoa, svaki nivo je lista tabela koje se pune paralelno
    private List<List<String>> levels;

    public DependencyGraph(Map<String, TableInfo> tables) {
        this.tables = tables;
    }

    /**
     * Izvršava topološko sortiranje i vraća nivoe.
     * Baca IllegalStateException ako postoji ciklus.
     */
    public List<List<String>> build() {
        levels = new ArrayList<>();

        // Kahn-ov algoritam za topološko sortiranje
        Map<String, Integer> inDegree = new HashMap<>(); // ime tabele -> broj tabela od kojih zavisi
        Map<String, Set<String>> dependents = new HashMap<>(); // ko zavisi od koga
        //smjer   → [student]   (student čeka na mene)
        //student → [ispit]     (ispit čeka na mene)
        //ispit   → []          (niko ne čeka na mene)

        // Inicijalizacija
        for (String tableName : tables.keySet()) {
            inDegree.put(tableName, 0);
            dependents.put(tableName, new HashSet<>());
        }

        // Popunim in-degree i dependents
        for (TableInfo table : tables.values()) {
            for (String dep : table.getDependsOn()) {

                // Preskoci self-referencirajuce tabele (tabela zavisi od sebe)
                if (dep.equals(table.getName())) {
                    log.warn("Tabela '{}' ima self-referencu, preskačem.", table.getName());
                    continue;
                }

                // Preskoci ako zavisnost nije u listi tabela
                if (!tables.containsKey(dep)) {
                    log.warn("Tabela '{}' zavisi od '{}' koja nije u šemi, preskačem.", table.getName(), dep);
                    continue;
                }

                inDegree.put(table.getName(), inDegree.get(table.getName()) + 1);
                dependents.get(dep).add(table.getName());
            }
        }

        // Kahn-ov algoritam — obrađuj tabele čiji je in-degree 0
        Queue<String> queue = new LinkedList<>();
        for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
            if (entry.getValue() == 0) {
                queue.add(entry.getKey());
            }
        }

        int processed = 0;
        while (!queue.isEmpty()) {
            List<String> currentLevel = new ArrayList<>(queue);
            levels.add(currentLevel);
            queue.clear();

            for (String tableName : currentLevel) {
                processed++;
                // Smanji in-degree svim tabelama koje zavise od ove
                for (String dependent : dependents.get(tableName)) {
                    int newDegree = inDegree.get(dependent) - 1;
                    inDegree.put(dependent, newDegree);
                    if (newDegree == 0) {
                        queue.add(dependent);
                    }
                }
            }
        }

        // Provjera kružnih zavisnosti
        if (processed != tables.size()) {
            List<String> circular = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : inDegree.entrySet()) {
                if (entry.getValue() > 0) circular.add(entry.getKey());
            }
            throw new IllegalStateException(
                    "Pronađena kružna zavisnost između tabela: " + circular);
        }

        log.info("Graf zavisnosti izgrađen — {} nivoa", levels.size());
        return levels;
    }

    /**
     * Ispisuje nivoe u konzolu.
     */
    public void printLevels() {
        if (levels == null) build();

        System.out.println("  GRAF ZAVISNOSTI — REDOSLJED PUNJENJA");

        for (int i = 0; i < levels.size(); i++) {
            List<String> level = levels.get(i);
            System.out.printf("  Nivo %d (paralelno): %s%n", i, level);

            // Ispiši zavisnosti za svaku tabelu
            for (String tableName : level) {
                TableInfo table = tables.get(tableName);
                if (!table.getDependsOn().isEmpty()) {
                    System.out.printf("    └── %s zavisi od: %s%n",
                            tableName, table.getDependsOn());
                } else {
                    System.out.printf("    └── %s (nema zavisnosti)%n", tableName);
                }
            }
            System.out.println();
        }
    }

    public List<List<String>> getLevels() {
        if (levels == null) build();
        return levels;
    }
}