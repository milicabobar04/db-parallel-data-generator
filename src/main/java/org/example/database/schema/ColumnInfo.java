package org.example.database.schema;


/**
 * Čuva podatke o jednoj koloni u tabeli.
 */

public class ColumnInfo {
    private String name;
    private String dataType;
    private boolean nullable;
    private boolean primaryKey;
    private boolean foreignKey;
    private boolean autoIncrement;
    private boolean unique;
    private String referencedTable;
    private String referencedColumn;

    public ColumnInfo(String name, String dataType, boolean nullable) {
        this.name = name;
        this.dataType = dataType;
        this.nullable = nullable;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("    ").append(name).append(" (").append(dataType).append(")");
        if (primaryKey)    sb.append(" [PK]");
        if (autoIncrement) sb.append(" [AUTO]");
        if (unique)        sb.append(" [UNIQUE]");
        if (foreignKey)    sb.append(" [FK -> ").append(referencedTable)
                .append(".").append(referencedColumn).append("]");
        if (!nullable)     sb.append(" NOT NULL");
        return sb.toString();
    }

    public String getName()                          { return name; }
    public void   setName(String name)               { this.name = name; }
    public String getDataType()                      { return dataType; }
    public void   setDataType(String dataType)       { this.dataType = dataType; }
    public boolean isNullable()                      { return nullable; }
    public void    setNullable(boolean nullable)     { this.nullable = nullable; }
    public boolean isPrimaryKey()                    { return primaryKey; }
    public void    setPrimaryKey(boolean pk)         { this.primaryKey = pk; }
    public boolean isForeignKey()                    { return foreignKey; }
    public void    setForeignKey(boolean fk)         { this.foreignKey = fk; }
    public boolean isAutoIncrement()                 { return autoIncrement; }
    public void    setAutoIncrement(boolean ai)      { this.autoIncrement = ai; }
    public boolean isUnique()                        { return unique; }
    public void    setUnique(boolean unique)         { this.unique = unique; }
    public String getReferencedTable()               { return referencedTable; }
    public void   setReferencedTable(String t)       { this.referencedTable = t; }
    public String getReferencedColumn()              { return referencedColumn; }
    public void   setReferencedColumn(String c)      { this.referencedColumn = c; }
}