package org.example.database.schema;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;
import java.sql.*;
import java.util.*;


/**
 * Čita šemu baze podataka — tabele, kolone i foreign key relacije.
 */
public class SchemaReader {

    private static final Logger log = LoggerFactory.getLogger(SchemaReader.class);

    private final Connection connection;
    private final String     databaseName;

    public SchemaReader(Connection connection, String databaseName) {
        this.connection   = connection;
        this.databaseName = databaseName;
    }

    public Map<String, TableInfo> readSchema() throws SQLException {
        Map<String, TableInfo> tables = new LinkedHashMap<>();

        List<String> tableNames = readTableNames();
        log.info("Pronađeno {} tabela u bazi '{}'", tableNames.size(), databaseName);

        for (String name : tableNames) {
            TableInfo tableInfo = new TableInfo(name);
            readColumns(tableInfo);
            tables.put(name, tableInfo);
        }

        readForeignKeys(tables);
        return tables;
    }

    private List<String> readTableNames() throws SQLException {
        List<String> names = new ArrayList<>();
        DatabaseMetaData meta = connection.getMetaData();
        try (ResultSet rs = meta.getTables(databaseName, null, "%", new String[]{"TABLE"})) {
            while (rs.next()) names.add(rs.getString("TABLE_NAME"));
        }
        return names;
    }

    private void readColumns(TableInfo tableInfo) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();

        // Čitaj PK kolone
        Set<String> primaryKeys = new HashSet<>();
        try (ResultSet pk = meta.getPrimaryKeys(databaseName, null, tableInfo.getName())) {
            while (pk.next()) primaryKeys.add(pk.getString("COLUMN_NAME"));
        }

        // Čitaj UNIQUE kolone
        Set<String> uniqueCols = new HashSet<>();
        try (ResultSet idx = meta.getIndexInfo(databaseName, null, tableInfo.getName(), true, false)) {
            while (idx.next()) {
                String colName = idx.getString("COLUMN_NAME");
                // Preskačemo PK
                if (colName != null && !primaryKeys.contains(colName)) {
                    uniqueCols.add(colName);
                }
            }
        }

        // Čitaj kolone
        try (ResultSet rs = meta.getColumns(databaseName, null, tableInfo.getName(), "%")) {
            while (rs.next()) {
                String  colName       = rs.getString("COLUMN_NAME");
                String  dataType      = rs.getString("TYPE_NAME");
                boolean nullable      = rs.getInt("NULLABLE") == DatabaseMetaData.columnNullable;
                boolean autoIncrement = "YES".equals(rs.getString("IS_AUTOINCREMENT"));

                ColumnInfo col = new ColumnInfo(colName, dataType, nullable);
                col.setPrimaryKey(primaryKeys.contains(colName));
                col.setAutoIncrement(autoIncrement);
                col.setUnique(uniqueCols.contains(colName));
                tableInfo.addColumn(col);
            }
        }
    }

    private void readForeignKeys(Map<String, TableInfo> tables) throws SQLException {
        DatabaseMetaData meta = connection.getMetaData();

        for (TableInfo tableInfo : tables.values()) {
            try (ResultSet rs = meta.getImportedKeys(databaseName, null, tableInfo.getName())) {
                while (rs.next()) {
                    String fkColumn         = rs.getString("FKCOLUMN_NAME");
                    String referencedTable  = rs.getString("PKTABLE_NAME");
                    String referencedColumn = rs.getString("PKCOLUMN_NAME");

                    for (ColumnInfo col : tableInfo.getColumns()) {
                        if (col.getName().equals(fkColumn)) {
                            col.setForeignKey(true);
                            col.setReferencedTable(referencedTable);
                            col.setReferencedColumn(referencedColumn);
                        }
                    }
                    tableInfo.addDependency(referencedTable);
                }
            }
        }
    }

    public void printSchema(Map<String, TableInfo> tables) {
        System.out.println("  SEMA BAZE: " + databaseName);
        for (TableInfo t : tables.values()) System.out.println(t);
    }
}







