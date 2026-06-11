package org.example.database.config;
/**
 * Enum koji predstavlja podržane tipove baza podataka.
 *
 * Koristi se prilikom konfiguracije konekcije sa bazom
 * i podešavanja Hibernate-a.
 */
public enum DatabaseType {
    MYSQL("MySQL", "com.mysql.cj.jdbc.Driver", "org.hibernate.dialect.MySQLDialect"),
    POSTGRESQL("PostgreSQL", "org.postgresql.Driver", "org.hibernate.dialect.PostgreSQLDialect");

    private final String displayName;
    private final String driverClass;
    private final String hibernateDialect;

    DatabaseType(String displayName, String driverClass, String hibernateDialect) {
        this.displayName = displayName;
        this.driverClass = driverClass;
        this.hibernateDialect = hibernateDialect;
    }

    public String getDisplayName()     { return displayName; }
    public String getDriverClass()     { return driverClass; }
    public String getHibernateDialect(){ return hibernateDialect; }
}
