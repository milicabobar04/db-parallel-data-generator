package org.example.database.filler;

import com.github.javafaker.Faker;
import org.example.database.schema.ColumnInfo;

import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Random;

/**
 * Generiše random podatke za svaku kolonu na osnovu tipa podatka.
 * Koristi JavaFaker za realističnije podatke.
 */


public class DataGenerator {

    private final Faker  faker  = new Faker(new Locale("en"));
    private final Random random = new Random();

    /**
     * Generise vrijednost za kolonu.
     * Vraca null za PK i FK kolone — TableFiller ih sam postavlja.
     */
    public Object generateValue(ColumnInfo column) {
        // FK kolone (ukljucujuci PK+FK) — TableFiller uzima iz FKCache
        if (column.isForeignKey()) return null;

        // AUTO_INCREMENT PK — baza sama generiše
        if (column.isPrimaryKey() && column.isAutoIncrement()) return null;

        // Rucni PK koji nije FK — TableFiller postavlja redni broj
        if (column.isPrimaryKey()) return null;

        String type = column.getDataType().toUpperCase();
        String name = column.getName().toLowerCase();

        return switch (type) {
            case "VARCHAR", "CHAR", "TEXT", "TINYTEXT", "MEDIUMTEXT",
                 "LONGTEXT", "VARCHAR2", "NVARCHAR", "NCHAR",
                 "BPCHAR", "CLOB"                          -> generateString(name);

            case "INT", "INTEGER", "SMALLINT", "TINYINT",
                 "INT4", "INT2", "SERIAL", "SERIAL4"       -> generateInt(name);

            case "BIGINT", "INT8", "BIGSERIAL", "SERIAL8"  -> generateLong();

            case "FLOAT", "DOUBLE", "REAL", "DECIMAL",
                 "NUMERIC", "FLOAT4", "FLOAT8",
                 "DOUBLE PRECISION"                        -> generateDouble();

            case "BOOLEAN", "BOOL", "BIT"                  -> random.nextBoolean();

            case "DATE"                                    -> generateDate(name);

            case "TIME"                                    -> generateTime();

            case "DATETIME", "TIMESTAMP"                   -> generateTimestamp();

            case "YEAR"                                    -> 2000 + random.nextInt(24);

            default                                        -> faker.lorem().word();
        };
    }

    // ── Generatori ────────────────────────────────────────────────────────

    private Object generateString(String name) {
        if (name.contains("ime") || name.contains("first"))   return faker.name().firstName();
        if (name.contains("prezime") || name.contains("last")) return faker.name().lastName();
        if (name.contains("email"))      return faker.internet().emailAddress();
        if (name.contains("telefon") || name.contains("phone")) return faker.phoneNumber().phoneNumber();
        if (name.contains("adresa") || name.contains("address")) return faker.address().streetAddress();
        if (name.contains("naziv") || name.contains("name"))
            return faker.lorem().words(2).toString().replace("[","").replace("]","").replace(",","");
        if (name.contains("opis") || name.contains("description")) return faker.lorem().sentence();
        if (name.contains("napomena") || name.contains("note"))    return faker.lorem().sentence();
        if (name.contains("titula") || name.contains("title")) {
            String[] t = {"dr", "prof. dr", "mr", "prof."};
            return t[random.nextInt(t.length)];
        }
        if (name.contains("indeks") || name.contains("index"))
            return faker.number().digits(4) + "/" + (2018 + random.nextInt(7));
        if (name.contains("zgrada") || name.contains("building"))
            return "Zgrada " + (char)('A' + random.nextInt(5));
        if (name.contains("kabinet") || name.contains("office"))
            return random.nextInt(3) + "" + (10 + random.nextInt(90));
        if (name.contains("dan") || name.contains("day")) {
            String[] d = {"Ponedjeljak","Utorak","Srijeda","Cetvrtak","Petak"};
            return d[random.nextInt(d.length)];
        }
        if (name.contains("tip") || name.contains("type")) {
            String[] t = {"Predavanje","Vjezbe","Laboratorija"};
            return t[random.nextInt(t.length)];
        }
        return faker.lorem().characters(5, 20);
    }

    private Object generateInt(String name) {
        if (name.contains("ocjena") || name.contains("grade"))    return 5 + random.nextInt(6);
        if (name.contains("espb")   || name.contains("credit"))   {
            int[] e = {3,4,5,6,7,8,10}; return e[random.nextInt(e.length)];
        }
        if (name.contains("semestar") || name.contains("semester")) return 1 + random.nextInt(8);
        if (name.contains("trajanje") || name.contains("duration")) return 3 + random.nextInt(3);
        if (name.contains("kapacitet")|| name.contains("capacity")) return 20 + random.nextInt(180);
        if (name.contains("godina")   || name.contains("year"))     return 2018 + random.nextInt(7);
        return random.nextInt(10000);
    }

    private Object generateLong()  { return (long) random.nextInt(1_000_000); }
    private Object generateDouble(){ return Math.round(random.nextDouble() * 100.0) / 10.0; }

    private Object generateDate(String name) {
        if (name.contains("rodjenja") || name.contains("birth")) {
            return Date.valueOf(LocalDate.of(1990, 1, 1).plusDays(random.nextInt(365 * 15)));
        }
        return Date.valueOf(LocalDate.of(2020, 1, 1).plusDays(random.nextInt(365 * 5)));
    }

    private Object generateTime() {
        return Time.valueOf(LocalTime.of(8 + random.nextInt(12), random.nextBoolean() ? 0 : 30));
    }

    private Object generateTimestamp() {
        return new Timestamp(System.currentTimeMillis()
                - (long) random.nextInt(365 * 24 * 3600) * 1000);
    }
}



