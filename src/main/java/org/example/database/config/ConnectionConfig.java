package org.example.database.config;

/**
 * Drži sve konekcionе parametre za bazu podataka.
 */
public class ConnectionConfig {

    private DatabaseType databaseType;
    private String host;
    private int port;
    private String databaseName;
    private String username;
    private String password;
    private int rowCount;

    public ConnectionConfig() {}

    public String buildJdbcUrl() {
        return switch (databaseType) {
            case MYSQL ->
                    "jdbc:mysql://" + host + ":" + port + "/" + databaseName
                            + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
            case POSTGRESQL ->
                    "jdbc:postgresql://" + host + ":" + port + "/" + databaseName;
        };
    }

    public static int defaultPort(DatabaseType type) {
        return switch (type) {
            case MYSQL      -> 3306;
            case POSTGRESQL -> 5432;
        };
    }

    public DatabaseType getDatabaseType() { return databaseType; }
    public void setDatabaseType(DatabaseType t) { this.databaseType = t; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public String getDatabaseName() { return databaseName; }
    public void setDatabaseName(String databaseName) { this.databaseName = databaseName; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public int getRowCount() { return rowCount; }
    public void setRowCount(int rowCount) { this.rowCount = rowCount; }

    @Override
    public String toString() {
        return String.format("[%s] %s@%s:%d/%s (rows=%d)",
                databaseType.getDisplayName(), username, host, port, databaseName, rowCount);
    }
}