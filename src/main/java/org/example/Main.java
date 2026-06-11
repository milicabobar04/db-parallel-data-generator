package org.example;

import java.sql.DriverManager;
import java.util.List;
import java.util.Scanner;

import org.example.database.config.ConnectionConfig;
import org.example.database.config.DatabaseType;
import org.example.database.config.HibernateUtil;
import org.example.database.filler.FKCache;
import org.example.database.filler.ParallelFiller;
import org.example.database.filler.TableFiller;
import org.example.database.graph.DependencyGraph;
import org.example.database.schema.SchemaReader;
import org.example.database.schema.TableInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.util.Map;
import org.hibernate.SessionFactory;



public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {

        Scanner          scanner = new Scanner(System.in);
        ConnectionConfig config  = collectConnectionParams(scanner);

        System.out.println("  Konfigurisano: " + config);

        try {
            // Korak 1: Testiranje konekcije direktnim JDBC-om
            System.out.println("  Testiram konekciju...");
            try (Connection conn = DriverManager.getConnection(
                    config.buildJdbcUrl(), config.getUsername(), config.getPassword())) {

                System.out.println("  ✔ Konekcija uspješna!\n");

                // Korak 2: Čitanje šeme baze
                System.out.println("  Čitanje šeme baze podataka...");
                SchemaReader          reader = new SchemaReader(conn, config.getDatabaseName());
                Map<String, TableInfo> tables = reader.readSchema();
                reader.printSchema(tables);

                // Korak 3: Graf zavisnosti
                System.out.println("  Gradim graf zavisnosti...");
                DependencyGraph  graph  = new DependencyGraph(tables);
                List<List<String>> levels = graph.build();
                graph.printLevels();

                // Korak 4+5: Hibernate SessionFactory + paralelno punjenje
                System.out.println("  Kreiram Hibernate SessionFactory...");
                SessionFactory sessionFactory = HibernateUtil.buildSessionFactory(config, tables);

                System.out.println("  Počinjem paralelno punjenje tabela...\n");
                FKCache        fkCache = new FKCache();
                ParallelFiller filler  = new ParallelFiller(
                        sessionFactory, tables, levels, config.getRowCount(), fkCache);

                List<TableFiller.FillResult> results = filler.fillAll();
                sessionFactory.close();

                // Ispis rezultata
                printResults(results);
            }

        } catch (Exception e) {
            log.error("Greška: {}", e.getMessage(), e);
            System.out.println("  ✘ Greška: " + e.getMessage());
        }

        scanner.close();
    }

    // ── Ispis rezultata ────────────────────────────────────────────────────

    private static void printResults(List<TableFiller.FillResult> results) {
        System.out.println("  REZULTATI PUNJENJA");
        System.out.printf("  %-15s %-8s %-22s %-22s %-10s%n",
                "Tabela", "Redovi", "Početak", "Kraj", "Trajanje");
        System.out.println("  " + "─".repeat(78));

        long ukupno = 0;
        for (TableFiller.FillResult r : results) {
            System.out.printf("  %-15s %-8d %-22s %-22s %s%n",
                    r.tableName, r.rowsInserted, r.startTime, r.endTime,
                    r.success ? r.getDurationMs() + "ms" : "GREŠKA: " + r.errorMessage);
            if (r.success) ukupno += r.getDurationMs();
        }

        System.out.println("  " + "─".repeat(78));
        System.out.printf("  Ukupno trajanje: %dms (%ds)%n", ukupno, ukupno / 1000);
    }

    // ── Prikupljanje parametara ────────────────────────────────────────────

    private static ConnectionConfig collectConnectionParams(Scanner sc) {
        ConnectionConfig config = new ConnectionConfig();

        System.out.println("\n  Odaberi tip baze podataka:");
        System.out.println("  1. MySQL");
        System.out.println("  2. PostgreSQL");
        System.out.print("  > ");
        int dbChoice = readInt(sc, 1, 2);
        config.setDatabaseType(dbChoice == 1 ? DatabaseType.MYSQL : DatabaseType.POSTGRESQL);

        int defaultPort = ConnectionConfig.defaultPort(config.getDatabaseType());

        System.out.print("\n  Host [localhost]: ");
        String host = sc.nextLine().trim();
        config.setHost(host.isEmpty() ? "localhost" : host);

        System.out.printf("  Port [%d]: ", defaultPort);
        String portStr = sc.nextLine().trim();
        config.setPort(portStr.isEmpty() ? defaultPort : Integer.parseInt(portStr));

        System.out.print("  Naziv baze: ");
        config.setDatabaseName(sc.nextLine().trim());

        System.out.print("  Korisničko ime: ");
        config.setUsername(sc.nextLine().trim());

        System.out.print("  Lozinka: ");
        config.setPassword(sc.nextLine());

        System.out.print("\n  Broj redova po tabeli (min 10001): ");
        int rows = readInt(sc, 10001, Integer.MAX_VALUE);
        config.setRowCount(rows);

        return config;
    }

    private static int readInt(Scanner sc, int min, int max) {
        while (true) {
            try {
                String line = sc.nextLine().trim();
                int    val  = Integer.parseInt(line);
                if (val >= min && val <= max) return val;
                System.out.printf("  Unesite broj između %d i %d: ", min, max);
            } catch (NumberFormatException e) {
                System.out.print("  Neispravan unos, pokušaj ponovo: ");
            }
        }
    }
}