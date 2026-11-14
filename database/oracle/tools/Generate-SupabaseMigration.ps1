param(
    [string]$Structure = (Join-Path $PSScriptRoot '../source/estructura_supabase_completa.csv'),
    [string]$Restrictions = (Join-Path $PSScriptRoot '../source/restricciones_supabase_completas.csv'),
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '../supabase-v2')
)
$ErrorActionPreference = 'Stop'
# Offline metadata compiler. CSV fields are data, never PowerShell or arbitrary SQL.
function Identifier([string]$value) {
    if ($value -cnotmatch '^[a-z][a-z0-9_]{0,127}$') { throw "Unsupported identifier: $value" }
    return '"' + $value.ToUpperInvariant() + '"'
}
function ColumnList([string]$value) {
    return (($value.Split(',') | ForEach-Object { Identifier $_.Trim() }) -join ', ')
}
function WriteGenerated([string]$name, [string[]]$lines) {
    $content = (($lines -join "`n") -replace "`r`n", "`n") + "`n"
    [IO.File]::WriteAllText((Join-Path $OutputDirectory $name), $content, [Text.UTF8Encoding]::new($false))
}
$tables = @(Import-Csv -Encoding UTF8 -LiteralPath $Structure)
$restrictionTables = @(Import-Csv -Encoding UTF8 -LiteralPath $Restrictions)
$catalog = [ordered]@{}
$constraints = @()
foreach ($table in $tables) {
    if ($table.table_schema -ne 'public' -or $catalog.Contains($table.table_name)) { throw 'Unexpected schema or duplicate table' }
    $null = Identifier $table.table_name
    $cols = $table.detalle_columnas | ConvertFrom-Json
    if ($cols.Count -ne [int]$table.total_columnas) { throw "Column count mismatch: $($table.table_name)" }
    $position = 0
    $seen = @{}
    foreach ($col in $cols) {
        $position++
        $null = Identifier $col.columna
        if ($seen.ContainsKey($col.columna) -or $col.posicion -ne $position) { throw 'Duplicate column or invalid position' }
        if ($col.identidad -ne 'NO' -or $col.permite_nulos -notin @('YES','NO')) { throw 'Unsupported column metadata' }
        $seen[$col.columna] = $true
    }
    $catalog[$table.table_name] = $cols
}
foreach ($table in $restrictionTables) {
    if ($table.esquema -ne 'public' -or -not $catalog.Contains($table.tabla)) { throw 'Unexpected constraint table' }
    $items = $table.detalle_restricciones | ConvertFrom-Json
    if ($items.Count -ne [int]$table.total_restricciones) { throw 'Constraint count mismatch' }
    foreach ($item in $items) {
        $constraints += [pscustomobject]@{ table=$table.tabla; name=$item.nombre; type=$item.tipo; source=$item.definicion }
    }
}
$columnCount = 0
foreach ($cols in $catalog.Values) { $columnCount += $cols.Count }
if ($catalog.Count -ne 38 -or $columnCount -ne 273 -or $constraints.Count -ne 133) { throw 'Expected exactly 38 tables / 273 columns / 133 constraints' }
if (@($constraints.name | Sort-Object -Unique).Count -ne 133) { throw 'Duplicate constraint names' }

# CHECK expressions are translated explicitly. Never emit arbitrary CSV expressions.
$checks = @{
    chk_asistencia_estado = "CHECK (`"ESTADO`" IN ('PRESENTE', 'TARDANZA', 'AUSENTE', 'TARDE'))"
    ck_experiment_status = "CHECK (`"STATUS`" IN ('queued', 'running', 'completed', 'failed'))"
    ck_expresion_sintetica = "CHECK (`"ORIGIN`" = 'sintetico')"
    ck_horario_dia = 'CHECK ("WEEKDAY" >= 0 AND "WEEKDAY" <= 6)'
    ck_horario_horas = 'CHECK ("END_TIME" > "START_TIME")'
    ck_incident_review = "CHECK (`"REVIEW_STATUS`" IN ('pending', 'confirmed', 'dismissed'))"
    ck_model_status = "CHECK (`"STATUS`" IN ('candidate', 'approved', 'retired'))"
    chk_evaluacion_peso = 'CHECK ("PESO" >= 0 AND "PESO" <= 100)'
    chk_nota_rango = 'CHECK ("NOTA" IS NULL OR ("NOTA" >= 0 AND "NOTA" <= 20))'
    chk_sesion_horas = 'CHECK ("HORA_FIN" > "HORA_INICIO")'
    chk_tolerancia = 'CHECK ("TOLERANCIA_MINUTOS" >= 0)'
}
$header = @('-- GENERATED from the two metadata CSVs; do not edit by hand.', '-- Oracle 26ai / FREEPDB1 / MONITOR_IA_V2. No data or credentials.', 'WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK', 'WHENEVER OSERROR EXIT FAILURE ROLLBACK', 'SET DEFINE OFF', '@@001_assert_target.sql')
$ddl = @($header) + '@@002_require_empty.sql'
$extra = @($header)
$identities = @()
$columnManifest = @()
$extraNames = @()
foreach ($tableName in $catalog.Keys) {
    $qt = Identifier $tableName
    $definitions = @()
    foreach ($col in $catalog[$tableName]) {
        $qc = Identifier $col.columna
        $type = switch ($col.tipo) {
            'integer' { 'NUMBER(10,0)' }
            'bigint' { 'NUMBER(19,0)' }
            'numeric' {
                if ($col.precision -lt 1 -or $col.precision -gt 38 -or $col.escala -lt 0 -or $col.escala -gt $col.precision) { throw 'Unsupported numeric precision' }
                'NUMBER({0},{1})' -f $col.precision,$col.escala
            }
            'character varying' {
                if ($col.longitud -lt 1 -or $col.longitud -gt 1000) { throw 'Unsupported varchar length' }
                'VARCHAR2({0} CHAR)' -f $col.longitud
            }
            'text' { 'CLOB' }
            'bytea' { 'BLOB' }
            'boolean' { 'BOOLEAN' }
            'json' { 'JSON' }
            'double precision' { 'BINARY_DOUBLE' }
            'date' { 'DATE' }
            'time without time zone' { 'INTERVAL DAY(1) TO SECOND(6)' }
            'timestamp without time zone' { 'TIMESTAMP(6)' }
            'timestamp with time zone' { 'TIMESTAMP(6) WITH TIME ZONE' }
            default { throw "Unmapped PostgreSQL type: $($col.tipo)" }
        }
        $default = ''
        if ($col.valor_predeterminado) {
            if ($col.valor_predeterminado -cmatch "^nextval\('[a-z][a-z0-9_]*'::regclass\)$" -and $col.tipo -in @('integer','bigint')) {
                $max = if ($col.tipo -eq 'integer') { '2147483647' } else { '9223372036854775807' }
                $default = " GENERATED BY DEFAULT AS IDENTITY (START WITH 1 INCREMENT BY 1 MAXVALUE $max NOCYCLE CACHE 100)"
                $identities += [pscustomobject]@{table=$tableName;column=$col.columna;source=$col.valor_predeterminado}
            } elseif ($col.valor_predeterminado -ceq 'now()' -and $col.tipo -eq 'timestamp without time zone') {
                $default = ' DEFAULT LOCALTIMESTAMP(6)'
            } else { throw "Unmapped default: $($col.valor_predeterminado)" }
        }
        $nullable = if ($col.permite_nulos -eq 'NO') { ' NOT NULL' } else { '' }
        $definitions += "  $qc $type$default$nullable"
        $columnManifest += [pscustomobject]@{ table=$tableName; column=$col.columna; position=$col.posicion; sourceType=$col.tipo; oracleType=$type; nullable=($col.permite_nulos -eq 'YES'); oracleDefault=$default.Trim() }
        $expression = switch ($col.tipo) {
            'integer' { "$qc BETWEEN -2147483648 AND 2147483647" }
            'bigint' { "$qc BETWEEN -9223372036854775808 AND 9223372036854775807" }
            'date' { "$qc = TRUNC($qc)" }
            'time without time zone' { "$qc >= INTERVAL '0' DAY AND $qc <= INTERVAL '1' DAY" }
            default { $null }
        }
        if ($expression) {
            $name = 'mia_type_' + $tableName + '_' + $col.columna
            $extraNames += $name
            $extra += "ALTER TABLE $qt ADD CONSTRAINT $(Identifier $name) CHECK ($expression) ENABLE VALIDATE;"
        }
    }
    $ddl += @('', "CREATE TABLE $qt (", ($definitions -join ",`n"), ');')
}
if ($identities.Count -ne 30) { throw 'Expected 30 serial defaults and no source IDENTITY columns' }

$translated = @()
foreach ($constraint in $constraints) {
    $definition = $constraint.source
    $sql = switch ($constraint.type) {
        'p' {
            if ($definition -cnotmatch '^PRIMARY KEY \(([a-z0-9_, ]+)\)$') { throw 'Unsupported PK' }
            'PRIMARY KEY (' + (ColumnList $Matches[1]) + ')'
        }
        'u' {
            if ($definition -cnotmatch '^UNIQUE \(([a-z0-9_, ]+)\)$') { throw 'Unsupported UNIQUE' }
            'UNIQUE (' + (ColumnList $Matches[1]) + ')'
        }
        'f' {
            if ($definition -cnotmatch '^FOREIGN KEY \(([a-z0-9_, ]+)\) REFERENCES ([a-z][a-z0-9_]*)\(([a-z0-9_, ]+)\)$') { throw 'Unsupported FK or referential action' }
            $childColumns = $Matches[1]; $parent = $Matches[2]; $parentColumns = $Matches[3]
            if (-not $catalog.Contains($parent)) { throw 'Unknown FK parent' }
            'FOREIGN KEY (' + (ColumnList $childColumns) + ') REFERENCES ' + (Identifier $parent) + ' (' + (ColumnList $parentColumns) + ')'
        }
        'c' {
            if (-not $checks.ContainsKey($constraint.name) -or $definition -cnotmatch '^CHECK \(.+\)$') { throw 'Unsupported CHECK' }
            $checks[$constraint.name]
        }
        default { throw 'Unsupported constraint type' }
    }
    $translated += [pscustomobject]@{table=$constraint.table;name=$constraint.name;type=$constraint.type;source=$definition;oracle=$sql}
}
# Validate endpoints/types against the metadata before emitting any SQL.
$dependencies = @{}
foreach ($tableName in $catalog.Keys) { $dependencies[$tableName] = @() }
foreach ($entry in $translated) {
    if ($entry.type -notin @('p','u','f')) { continue }
    $null = $entry.source -match '^[^(]+\(([^)]+)\)'
    $childColumns = @($Matches[1].Split(',').Trim())
    foreach ($column in $childColumns) {
        if ($column -notin $catalog[$entry.table].columna) { throw 'Constraint references a missing column' }
    }
    if ($entry.type -ne 'f') { continue }
    $null = $entry.source -match 'REFERENCES ([a-z_]+)\(([^)]+)\)'
    $parent = $Matches[1]; $parentColumns = @($Matches[2].Split(',').Trim())
    if ($childColumns.Count -ne $parentColumns.Count) { throw 'FK column count mismatch' }
    $parentKey = $false
    foreach ($candidate in $translated) {
        if ($candidate.table -eq $parent -and $candidate.type -in @('p','u')) {
            $null = $candidate.source -match '\(([^)]+)\)'
            if (($Matches[1].Split(',').Trim() -join ',') -eq ($parentColumns -join ',')) { $parentKey = $true }
        }
    }
    if (-not $parentKey) { throw 'FK does not reference a PK/UNIQUE key' }
    for ($i = 0; $i -lt $childColumns.Count; $i++) {
        $childColumn = $catalog[$entry.table] | Where-Object columna -eq $childColumns[$i]
        $parentColumn = $catalog[$parent] | Where-Object columna -eq $parentColumns[$i]
        if (-not $parentColumn -or $childColumn.tipo -ne $parentColumn.tipo) { throw "FK type mismatch $($entry.name): $($entry.table).$($childColumns[$i]) [$($childColumn.tipo)] -> $parent.$($parentColumns[$i]) [$($parentColumn.tipo)]" }
    }
    if ($parent -ne $entry.table) { $dependencies[$entry.table] += $parent }
}
$loadOrder = @()
while ($loadOrder.Count -lt $catalog.Count) {
    $ready = @($catalog.Keys | Where-Object { $_ -notin $loadOrder -and @($dependencies[$_] | Where-Object { $_ -notin $loadOrder }).Count -eq 0 })
    if ($ready.Count -eq 0) { throw 'Cross-table dependency cycle requires manual design' }
    $loadOrder += $ready
}
# Tables first; PK/UNIQUE/CHECK next; all FKs last, including USUARIOS self-reference.
$keys = @($header); $fks = @($header); $indexes = @($header); $indexManifest = @()
foreach ($entry in $translated) {
    $statement = "ALTER TABLE $(Identifier $entry.table) ADD CONSTRAINT $(Identifier $entry.name) $($entry.oracle) ENABLE VALIDATE;"
    if ($entry.type -ne 'f') { $keys += $statement; continue }
    $fks += $statement
    $null = $entry.source -match '^FOREIGN KEY \(([^)]+)\)'
    $fkCols = @($Matches[1].Split(',').Trim())
    $covered = $false
    foreach ($key in $translated) {
        if ($key.table -eq $entry.table -and $key.type -in @('p','u')) {
            $null = $key.source -match '\(([^)]+)\)'
            $keyCols = @($Matches[1].Split(',').Trim())
            if ($keyCols.Count -ge $fkCols.Count -and ($keyCols[0..($fkCols.Count-1)] -join ',') -eq ($fkCols -join ',')) { $covered = $true }
        }
    }
    if (-not $covered) {
        $indexName = 'mia_ix_' + $entry.name
        $indexes += "CREATE INDEX $(Identifier $indexName) ON $(Identifier $entry.table) ($(ColumnList ($fkCols -join ',')));"
        $indexManifest += [pscustomobject]@{table=$entry.table;name=$indexName;columns=$fkCols}
    }
}
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
WriteGenerated '010_tables.sql' $ddl
WriteGenerated '020_keys_checks.sql' $keys
WriteGenerated '021_type_checks.sql' $extra
WriteGenerated '030_foreign_keys.sql' $fks
WriteGenerated '040_fk_indexes.sql' $indexes
$align = @($header) + @('-- OPTIONAL, only AFTER a separately approved data import, with writers stopped.', '-- This is DDL and commits implicitly; it locks each table. Never part of install.')
foreach ($identity in $identities) {
    $identityColumn = $catalog[$identity.table] | Where-Object columna -eq $identity.column
    $alignMax = if ($identityColumn.tipo -eq 'integer') { '2147483647' } else { '9223372036854775807' }
    $align += "ALTER TABLE $(Identifier $identity.table) MODIFY ($(Identifier $identity.column) GENERATED BY DEFAULT AS IDENTITY (START WITH LIMIT VALUE INCREMENT BY 1 MAXVALUE $alignMax NOCYCLE CACHE 100));"
}
WriteGenerated 'optional_align_identities_after_import.sql' $align
$tableList = ($catalog.Keys | ForEach-Object { "'" + $_.ToUpperInvariant() + "'" }) -join ",`n  "
WriteGenerated 'table_names.sql.inc' @($tableList)
WriteGenerated 'dependency-order.txt' (@('Candidate parent-first order for a FUTURE approved data import.', 'USUARIOS.CREADO_POR is self-referential: insert parent users first; cycles need a reviewed staged import.', 'This is not an import script. No rows have been exported or loaded.', '') + $loadOrder)
$constraintNames = ($translated | ForEach-Object { "'" + $_.name.ToUpperInvariant() + "'" }) -join ",`n  "
$typeCheckNames = ($extraNames | ForEach-Object { "'" + $_.ToUpperInvariant() + "'" }) -join ",`n  "
$verify = @($header) + @(
    'SET SERVEROUTPUT ON',
    'DECLARE',
    '  n NUMBER;',
    'BEGIN',
    "  SELECT COUNT(*) INTO n FROM user_tables WHERE table_name IN ($tableList);",
    "  IF n <> 38 THEN RAISE_APPLICATION_ERROR(-20010, 'Expected 38 source tables'); END IF;",
    "  SELECT COUNT(*) INTO n FROM user_tab_columns WHERE table_name IN ($tableList);",
    "  IF n <> 273 THEN RAISE_APPLICATION_ERROR(-20011, 'Expected 273 source columns'); END IF;",
    "  SELECT COUNT(*) INTO n FROM user_constraints WHERE constraint_name IN ($constraintNames) AND status = 'ENABLED' AND validated = 'VALIDATED';",
    "  IF n <> 133 THEN RAISE_APPLICATION_ERROR(-20012, 'Expected 133 enabled/validated source constraints'); END IF;",
    "  SELECT COUNT(*) INTO n FROM user_constraints WHERE constraint_name IN ($typeCheckNames) AND status = 'ENABLED' AND validated = 'VALIDATED';",
    "  IF n <> $($extraNames.Count) THEN RAISE_APPLICATION_ERROR(-20013, 'Missing type preservation checks'); END IF;",
    "  SELECT COUNT(*) INTO n FROM user_tab_identity_cols WHERE table_name IN ($tableList) AND generation_type = 'BY DEFAULT';",
    "  IF n <> 30 THEN RAISE_APPLICATION_ERROR(-20014, 'Expected 30 BY DEFAULT identities'); END IF;",
    "  SELECT COUNT(*) INTO n FROM user_constraints WHERE table_name IN ($tableList) AND (status <> 'ENABLED' OR validated <> 'VALIDATED');",
    "  IF n <> 0 THEN RAISE_APPLICATION_ERROR(-20015, 'Disabled/unvalidated constraints found'); END IF;"
)
foreach ($index in $indexManifest) {
    $verify += "  SELECT COUNT(*) INTO n FROM user_indexes WHERE index_name = '$($index.name.ToUpperInvariant())' AND status = 'VALID';"
    $verify += "  IF n <> 1 THEN RAISE_APPLICATION_ERROR(-20016, 'Missing/invalid FK index: $($index.name)'); END IF;"
}
$verify += @(
    "  DBMS_OUTPUT.PUT_LINE('Metadata verified: 38 tables / 273 columns / 133 source constraints / 30 identities.');",
    'END;', '/',
    "SELECT constraint_type, COUNT(*) AS total FROM user_constraints WHERE table_name IN ($tableList) GROUP BY constraint_type ORDER BY constraint_type;",
    "SELECT table_name, column_name, data_type, nullable, data_default, identity_column FROM user_tab_columns WHERE table_name IN ($tableList) ORDER BY table_name, column_id;",
    '-- These checks verify installed metadata, not application integration or source data.'
)
WriteGenerated '090_verify.sql' $verify
$counts = [ordered]@{}
foreach ($typeCode in @('p','u','c','f')) { $counts[$typeCode] = @($constraints | Where-Object type -eq $typeCode).Count }
$manifest = [ordered]@{
    target='Oracle 26ai'; pdb='FREEPDB1'; schema='MONITOR_IA_V2'
    sourceHashes=[ordered]@{structure=(Get-FileHash -Algorithm SHA256 -LiteralPath $Structure).Hash; restrictions=(Get-FileHash -Algorithm SHA256 -LiteralPath $Restrictions).Hash}
    tableCount=$catalog.Count; columnCount=$columnCount; sourceConstraintCount=$constraints.Count
    sourceConstraintTypes=$counts; identityCount=$identities.Count; typeCheckCount=$extraNames.Count; fkIndexCount=$indexManifest.Count
    tables=@($catalog.Keys); parentFirstOrder=$loadOrder; columns=$columnManifest; constraints=$translated; typeChecks=$extraNames; identities=$identities; fkIndexes=$indexManifest
}
WriteGenerated 'manifest.json' @($manifest | ConvertTo-Json -Depth 12)
Write-Output ("Generated {0} tables, {1} columns, {2} source constraints, {3} type checks, {4} identities, {5} FK indexes. Oracle not contacted." -f $catalog.Count,$columnCount,$constraints.Count,$extraNames.Count,$identities.Count,$indexManifest.Count)
