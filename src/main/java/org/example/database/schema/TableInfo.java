package org.example.database.schema;

import java.util.ArrayList;
import java.util.List;

/**
 * Čuva podatke o jednoj tabeli — kolone i od kojih tabela zavisi.
 */

public class TableInfo {

    private String name;
    private List<ColumnInfo> columns   = new ArrayList<>();
    private List<String>     dependsOn = new ArrayList<>();

    public TableInfo(String name) { this.name = name; }

    public void addColumn(ColumnInfo col) { columns.add(col); }

    public void addDependency(String tableName) {
        if (!dependsOn.contains(tableName)) dependsOn.add(tableName);
    }

    /** Vraca true ako tabela ima kompozitni PK (vise od jedne PK kolone). */
    public boolean hasCompositePk() {
        return columns.stream().filter(ColumnInfo::isPrimaryKey).count() > 1;
    }

    /** Vraca listu PK kolona. */
    public List<ColumnInfo> getPkColumns() {
        return columns.stream().filter(ColumnInfo::isPrimaryKey).toList();
    }

    /** Vraca true ako tabela ima kompozitni PK i bar jedna PK kolona je FK. */
    public boolean isJunctionTable() {
        List<ColumnInfo> pks = getPkColumns();
        return pks.size() > 1 && pks.stream().anyMatch(ColumnInfo::isForeignKey);
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Tabela: ").append(name);
        if (isJunctionTable()) sb.append(" [VEZNA]");
        sb.append("\n");
        for (ColumnInfo col : columns) sb.append(col).append("\n");
        if (!dependsOn.isEmpty()) sb.append("  Zavisi od: ").append(dependsOn).append("\n");
        return sb.toString();
    }

    public String           getName()      { return name; }
    public void             setName(String n) { this.name = n; }
    public List<ColumnInfo> getColumns()   { return columns; }
    public List<String>     getDependsOn() { return dependsOn; }
}
