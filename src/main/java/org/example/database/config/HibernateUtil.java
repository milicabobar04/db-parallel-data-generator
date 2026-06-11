package org.example.database.config;
import org.example.database.schema.ColumnInfo;
import org.example.database.schema.TableInfo;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.mapping.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.List;


/**
 * Kreira Hibernate SessionFactory sa dinamickim entity mappingima.
 */
public class HibernateUtil {

    private static final Logger log = LoggerFactory.getLogger(HibernateUtil.class);

    public static SessionFactory buildSessionFactory(ConnectionConfig config,
                                                     Map<String, TableInfo> tables) {
        try {
            Configuration cfg = new Configuration();

            // ── Konekcioni parametri ──────────────────────────────────────
            cfg.setProperty("hibernate.connection.driver_class",
                    config.getDatabaseType().getDriverClass());
            cfg.setProperty("hibernate.connection.url",      config.buildJdbcUrl());
            cfg.setProperty("hibernate.connection.username", config.getUsername());
            cfg.setProperty("hibernate.connection.password", config.getPassword());
            cfg.setProperty("hibernate.dialect",
                    config.getDatabaseType().getHibernateDialect());

            // ── Pool podesavanja ──────────────────────────────────────────
            cfg.setProperty("hibernate.connection.pool_size", "20");

            // ── Misc ──────────────────────────────────────────────────────
            cfg.setProperty("hibernate.show_sql",            "false");
            cfg.setProperty("hibernate.format_sql",          "false");
            cfg.setProperty("hibernate.hbm2ddl.auto",        "none");
            cfg.setProperty("hibernate.default_entity_mode", "dynamic-map");

            // ── Dinamicki HBM XML mapping za svaku tabelu ─────────────────
            for (TableInfo table : tables.values()) {
                String hbmXml = buildHbmXml(table, config.getDatabaseType());
                cfg.addInputStream(
                        new ByteArrayInputStream(hbmXml.getBytes(StandardCharsets.UTF_8))
                );
            }

            SessionFactory factory = cfg.buildSessionFactory();
            log.info("SessionFactory kreiran za {} tabela", tables.size());
            return factory;

        } catch (Exception e) {
            log.error("Greška pri kreiranju SessionFactory: {}", e.getMessage(), e);
            throw new RuntimeException("Nije moguće kreirati SessionFactory", e);
        }
    }

    /**
     * Gradi HBM XML string za jednu tabelu.
     */
    private static String buildHbmXml(TableInfo tableInfo, DatabaseType dbType) {
        List<ColumnInfo> pkCols = tableInfo.getColumns().stream()
                .filter(ColumnInfo::isPrimaryKey)
                .toList();

        if (pkCols.isEmpty()) {
            throw new RuntimeException("Tabela '" + tableInfo.getName() +
                    "' nema primarni ključ — ne može se mapirati.");
        }

        StringBuilder xml = new StringBuilder();

        // ── XML zaglavlje i DTD ───────────────────────────────────────────
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<!DOCTYPE hibernate-mapping PUBLIC\n");
        xml.append("  \"-//Hibernate/Hibernate Mapping DTD 3.0//EN\"\n");
        xml.append("  \"http://www.hibernate.org/dtd/hibernate-mapping-3.0.dtd\">\n");
        xml.append("<hibernate-mapping>\n");

        // ── Pocetak class elementa ────────────────────────────────────────
        xml.append("  <class entity-name=\"").append(tableInfo.getName()).append("\"")
                .append(" table=\"").append(tableInfo.getName()).append("\">\n");

        // ── Primarni kljuc ────────────────────────────────────────────────
        if (pkCols.size() == 1) {
            ColumnInfo pk = pkCols.get(0);
            xml.append("    <id name=\"").append(pk.getName()).append("\"")
                    .append(" type=\"").append(hibernateType(pk.getDataType())).append("\"")
                    .append(" column=\"").append(pk.getName()).append("\">\n");

            if (pk.isAutoIncrement()) {
                if (dbType == DatabaseType.POSTGRESQL) {
                    // PostgreSQL SERIAL kreira sequence kao "tabela_kolona_seq"
                    String seqName = tableInfo.getName() + "_" + pk.getName() + "_seq";
                    xml.append("      <generator class=\"sequence\">\n");
                    xml.append("        <param name=\"sequence\">")
                            .append(seqName)
                            .append("</param>\n");
                    xml.append("        <param name=\"increment_size\">1</param>\n");
                    xml.append("      </generator>\n");
                } else {
                    // MySQL — AUTO_INCREMENT
                    xml.append("      <generator class=\"native\"/>\n");
                }
            } else {
                xml.append("      <generator class=\"assigned\"/>\n");
            }

            xml.append("    </id>\n");

        } else {
            // Kompozitni PK
            xml.append("    <composite-id>\n");
            for (ColumnInfo pk : pkCols) {
                xml.append("      <key-property name=\"").append(pk.getName()).append("\"")
                        .append(" type=\"").append(hibernateType(pk.getDataType())).append("\"")
                        .append(" column=\"").append(pk.getName()).append("\"/>\n");
            }
            xml.append("    </composite-id>\n");
        }

        // ── Ostale kolone (ne-PK) ─────────────────────────────────────────
        for (ColumnInfo col : tableInfo.getColumns()) {
            if (col.isPrimaryKey()) continue;

            xml.append("    <property name=\"").append(col.getName()).append("\"")
                    .append(" type=\"").append(hibernateType(col.getDataType())).append("\"")
                    .append(" column=\"").append(col.getName()).append("\"")
                    .append(" not-null=\"").append(!col.isNullable()).append("\"")
                    .append("/>\n");
        }

        xml.append("  </class>\n");
        xml.append("</hibernate-mapping>\n");

        return xml.toString();
    }

    /**
     * Mapira SQL tip na Hibernate tip.
     */
    private static String hibernateType(String sqlType) {
        return switch (sqlType.toUpperCase()) {
            case "INT", "INTEGER", "INT4",
                 "SMALLINT", "INT2", "TINYINT"    -> "integer";
            case "BIGINT", "INT8",
                 "BIGSERIAL", "SERIAL8"            -> "long";
            case "SERIAL", "SERIAL4"               -> "integer";
            case "FLOAT", "FLOAT4", "REAL"         -> "float";
            case "DOUBLE", "FLOAT8",
                 "DOUBLE PRECISION"                -> "double";
            case "DECIMAL", "NUMERIC"              -> "big_decimal";
            case "BOOLEAN", "BOOL", "BIT"          -> "boolean";
            case "DATE"                            -> "date";
            case "TIME"                            -> "time";
            case "DATETIME", "TIMESTAMP"           -> "timestamp";
            case "VARCHAR", "VARCHAR2", "NVARCHAR",
                 "CHAR", "NCHAR", "BPCHAR"         -> "string";
            case "TEXT", "TINYTEXT",
                 "MEDIUMTEXT", "LONGTEXT", "CLOB"  -> "text";
            default                                -> "string";
        };
    }
}

/*
PRIMJER Hibernate XML mappinga za tabelu "student":

<class entity-name="student" table="student">

    <id name="id" type="integer" column="id">
        <generator class="native"/>
    </id>

    <property name="ime" type="string" column="ime" not-null="false"/>

    <property name="godine" type="integer" column="godine" not-null="false"/>

</class>
*/