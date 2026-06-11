package org.example.database.filler;

import org.example.database.schema.TableInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import org.hibernate.SessionFactory;

/**
 * Puni tabele paralelno koristeci ExecutorService.
 * Tabele na istom nivou grafa zavisnosti pune se istovremeno.
 * Tabele na razlicitim nivoima pune se sekvencijalno.
 *
 * Svaki thread dobija svoju Hibernate Session
 */

public class ParallelFiller {

    private static final Logger log = LoggerFactory.getLogger(ParallelFiller.class);

    private final SessionFactory         sessionFactory;
    private final Map<String, TableInfo> tables;
    private final List<List<String>>     levels;
    private final int                    rowCount;
    private final FKCache                fkCache;
    private final UniqueTracker          uniqueTracker;
    private final int                    threadCount;

    public ParallelFiller(SessionFactory sessionFactory,
                          Map<String, TableInfo> tables,
                          List<List<String>> levels,
                          int rowCount,
                          FKCache fkCache) {
        this.sessionFactory = sessionFactory;
        this.tables         = tables;
        this.levels         = levels;
        this.rowCount       = rowCount;
        this.fkCache        = fkCache;
        this.uniqueTracker  = new UniqueTracker(); // jedan za sve threadove
        this.threadCount    = Math.min(
                Runtime.getRuntime().availableProcessors(),
                levels.stream().mapToInt(List::size).max().orElse(1)
        );
        log.info("ParallelFiller: {} thread-ova", threadCount);
    }

    public List<TableFiller.FillResult> fillAll() throws InterruptedException {
        List<TableFiller.FillResult> allResults = new ArrayList<>();
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        try {
            for (int i = 0; i < levels.size(); i++) {
                List<String> level = levels.get(i);
                System.out.printf("%n── Nivo %d — %d tabela(e) pune se paralelno ──%n",
                        i, level.size());
                log.info("Nivo {} — tabele: {}", i, level);

                List<Callable<TableFiller.FillResult>> tasks = new ArrayList<>();
                for (String tableName : level) {
                    TableInfo table = tables.get(tableName);
                    tasks.add(() -> {
                        TableFiller filler = new TableFiller(
                                sessionFactory, table, rowCount, fkCache, uniqueTracker);
                        return filler.fill();
                    });
                }

                List<Future<TableFiller.FillResult>> futures = executor.invokeAll(tasks);
                for (Future<TableFiller.FillResult> future : futures) {
                    try {
                        allResults.add(future.get());
                    } catch (ExecutionException e) {
                        log.error("Thread greška: {}", e.getCause().getMessage());
                    }
                }
                log.info("Nivo {} završen.", i);
            }
        } finally {
            executor.shutdown();
            if (!executor.awaitTermination(120, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        }
        return allResults;
    }
}