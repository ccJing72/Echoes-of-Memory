class LocalDatabaseConfig {
  const LocalDatabaseConfig({
    required this.databaseName,
    required this.schemaVersion,
  });

  final String databaseName;
  final int schemaVersion;
}

const suiyiLocalDatabaseConfig = LocalDatabaseConfig(
  databaseName: 'suiyi_app.sqlite',
  schemaVersion: 1,
);
