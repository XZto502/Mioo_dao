"""Verify Room database migrations (v4..latest) against exported schemas and DAO queries."""
import json
import re
import sqlite3
import textwrap
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "app/src/main/java/com/mioo/dao"
SCHEMAS = ROOT / "app/schemas/com.mioo.dao.data.local.AppDatabase"


def read_target_version() -> int:
    app_db = (SOURCE / "data/local/AppDatabase.kt").read_text(encoding="utf-8")
    match = re.search(r"@Database\b[\s\S]*?\bversion\s*=\s*(\d+)", app_db)
    if not match:
        raise RuntimeError("Could not locate AppDatabase @Database(version = ...)")
    return int(match.group(1))


def create_schema(connection: sqlite3.Connection, version: int) -> dict:
    schema_path = SCHEMAS / f"{version}.json"
    if not schema_path.exists():
        raise FileNotFoundError(f"Missing Room schema file: {schema_path}")
    schema = json.loads(schema_path.read_text(encoding="utf-8"))["database"]
    for entity in schema["entities"]:
        connection.execute(entity["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
        for index in entity.get("indices", []):
            connection.execute(index["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
    return schema


def queries(file_name: str) -> dict[str, str]:
    source = (SOURCE / f"data/local/{file_name}.kt").read_text(encoding="utf-8")
    result: dict[str, str] = {}
    for match in re.finditer(r'@Query\((""".*?"""|"[^"\n]*")\)', source, re.S):
        fn_match = re.search(r"fun\s+(\w+)", source[match.end():])
        if fn_match:
            result[fn_match.group(1)] = match.group(1).strip('"')
    return result


def skip_ws_and_comments(src: str, i: int) -> int:
    n = len(src)
    while i < n:
        if src[i].isspace():
            i += 1
        elif src.startswith("//", i):
            nl = src.find("\n", i)
            i = n if nl == -1 else nl + 1
        elif src.startswith("/*", i):
            end = src.find("*/", i + 2)
            if end == -1:
                raise ValueError(f"Unterminated block comment at {i}")
            i = end + 2
        else:
            break
    return i


def read_kotlin_string(src: str, i: int) -> tuple[str, int]:
    """Read a Kotlin triple-quoted or single-quoted string literal starting at i."""
    if src.startswith('"""', i):
        end = src.find('"""', i + 3)
        if end == -1:
            raise ValueError(f"Unterminated triple-quoted string at {i}")
        raw = src[i + 3:end]
        j = end + 3
        if src.startswith(".trimIndent()", j):
            raw = textwrap.dedent(raw)
            if raw.startswith("\n"):
                raw = raw[1:]
            if raw.endswith("\n"):
                raw = raw[:-1]
            j += len(".trimIndent()")
        return raw, j

    assert src[i] == '"'
    out: list[str] = []
    j = i + 1
    n = len(src)
    while j < n:
        ch = src[j]
        if ch == "\\":
            if j + 1 >= n:
                raise ValueError(f"Trailing backslash in string at {i}")
            esc = src[j + 1]
            out.append({"n": "\n", "r": "\r", "t": "\t", '"': '"', "\\": "\\", "$": "$"}.get(esc, esc))
            j += 2
        elif ch == '"':
            return "".join(out), j + 1
        else:
            out.append(ch)
            j += 1
    raise ValueError(f"Unterminated string literal at {i}")


def find_matching_delim(src: str, open_idx: int, open_ch: str, close_ch: str) -> int:
    depth = 0
    i = open_idx
    n = len(src)
    while i < n:
        ch = src[i]
        if ch == "/" and src.startswith("//", i):
            nl = src.find("\n", i)
            i = n if nl == -1 else nl + 1
            continue
        if ch == "/" and src.startswith("/*", i):
            end = src.find("*/", i + 2)
            i = n if end == -1 else end + 2
            continue
        if ch == '"':
            _, i = read_kotlin_string(src, i)
            continue
        if ch == open_ch:
            depth += 1
        elif ch == close_ch:
            depth -= 1
            if depth == 0:
                return i
        i += 1
    raise ValueError(f"Unbalanced {open_ch}...{close_ch} starting at {open_idx}")


def eval_kotlin_string_expr(expr: str) -> str:
    parts: list[str] = []
    i = 0
    n = len(expr)
    while True:
        i = skip_ws_and_comments(expr, i)
        if i >= n:
            break
        if expr[i] != '"':
            raise ValueError(f"Unsupported non-literal token in db.execSQL(...): {expr[i:i + 40]!r}")
        piece, i = read_kotlin_string(expr, i)
        parts.append(piece)
        i = skip_ws_and_comments(expr, i)
        if i >= n:
            break
        if expr[i] != "+":
            raise ValueError(f"Expected '+' in db.execSQL(...) concatenation, got: {expr[i:i + 40]!r}")
        i += 1
    if not parts:
        raise ValueError(f"Empty db.execSQL(...) expression: {expr!r}")
    return "".join(parts)


def extract_migration_bodies(module_src: str) -> dict[tuple[int, int], str]:
    pattern = re.compile(
        r"\bval\s+MIGRATION_(\d+)_(\d+)\s*=\s*object\s*:\s*Migration\(\s*\1\s*,\s*\2\s*\)\s*\{"
    )
    bodies: dict[tuple[int, int], str] = {}
    for match in pattern.finditer(module_src):
        from_v, to_v = int(match.group(1)), int(match.group(2))
        open_brace = match.end() - 1
        close_brace = find_matching_delim(module_src, open_brace, "{", "}")
        bodies[(from_v, to_v)] = module_src[open_brace + 1:close_brace]
    return bodies


def verify_registered_migrations(module_src: str, target_version: int) -> None:
    add_match = re.search(r"\.addMigrations\(([^)]*)\)", module_src, re.S)
    if not add_match:
        raise RuntimeError("Could not find .addMigrations(...) in DatabaseModule.kt")
    registered = set(re.findall(r"MIGRATION_(\d+)_(\d+)", add_match.group(1)))
    expected = {(str(v), str(v + 1)) for v in range(4, target_version)}
    missing = sorted(expected - registered, key=lambda x: int(x[0]))
    if missing:
        raise AssertionError(f"Unregistered migrations in DatabaseModule.addMigrations: {missing}")


def table_columns(conn: sqlite3.Connection, table: str) -> set[str]:
    return {row[1] for row in conn.execute(f"PRAGMA table_info(`{table}`)").fetchall()}


def execute_migration_block(conn: sqlite3.Connection, body: str, column_vars: dict[str, str]) -> None:
    # Track column-list variables mapped to table names.
    for m in re.finditer(
        r'val\s+(\w+)\s*=\s*db\.tableColumns\(\s*"([^"]+)"\s*\)', body
    ):
        column_vars[m.group(1)] = m.group(2)
    for m in re.finditer(
        r'val\s+(\w+)\s*=\s*mutableListOf<String>\(\)[\s\S]*?PRAGMA table_info\(`([^`]+)`\)',
        body,
    ):
        column_vars[m.group(1)] = m.group(2)

    i = 0
    n = len(body)
    while i < n:
        i = skip_ws_and_comments(body, i)
        if i >= n:
            break
        if body[i] == '"':
            _, i = read_kotlin_string(body, i)
            continue

        if body.startswith("if", i) and (i + 2 == n or not (body[i + 2].isalnum() or body[i + 2] == "_")):
            cond_open = skip_ws_and_comments(body, i + 2)
            if cond_open < n and body[cond_open] == "(":
                cond_close = find_matching_delim(body, cond_open, "(", ")")
                cond_expr = body[cond_open + 1:cond_close].strip()
                then_start = skip_ws_and_comments(body, cond_close + 1)
                if then_start < n and body[then_start] == "{":
                    then_end = find_matching_delim(body, then_start, "{", "}")
                    guard = re.fullmatch(r'"([^"]+)"\s*!in\s*(\w+)', cond_expr)
                    if not guard:
                        raise ValueError(f"Unsupported migration if-condition: {cond_expr!r}")
                    col_name, var_name = guard.group(1), guard.group(2)
                    if var_name not in column_vars:
                        raise ValueError(f"Unknown column variable {var_name!r} in guard {cond_expr!r}")
                    if col_name not in table_columns(conn, column_vars[var_name]):
                        execute_migration_block(conn, body[then_start + 1:then_end], dict(column_vars))
                    i = then_end + 1
                    continue

        if body.startswith("db.execSQL", i):
            paren_open = skip_ws_and_comments(body, i + len("db.execSQL"))
            if paren_open < n and body[paren_open] == "(":
                paren_close = find_matching_delim(body, paren_open, "(", ")")
                sql = eval_kotlin_string_expr(body[paren_open + 1:paren_close])
                conn.execute(sql)
                i = paren_close + 1
                continue

        i += 1


def run_migration(conn: sqlite3.Connection, bodies: dict[tuple[int, int], str], from_v: int, to_v: int) -> None:
    key = (from_v, to_v)
    if key not in bodies:
        raise KeyError(f"Missing MIGRATION_{from_v}_{to_v} in DatabaseModule.kt")
    execute_migration_block(conn, bodies[key], {})


def inspect_schema(conn: sqlite3.Connection) -> dict:
    tables = sorted(
        row[0]
        for row in conn.execute(
            "SELECT name FROM sqlite_master WHERE type='table' "
            "AND name NOT IN ('sqlite_sequence', 'room_master_table')"
        ).fetchall()
    )
    snapshot: dict[str, dict] = {}
    for table in tables:
        cols = {
            row[1]: (row[2], row[3], row[4], row[5])
            for row in conn.execute(f"PRAGMA table_info(`{table}`)").fetchall()
        }
        indices: dict[str, tuple[int, list[str]]] = {}
        for idx_row in conn.execute(f"PRAGMA index_list(`{table}`)").fetchall():
            idx_name, is_unique = idx_row[1], idx_row[2]
            if idx_name.startswith("sqlite_autoindex_"):
                continue
            idx_cols = [
                col_row[2]
                for col_row in sorted(
                    conn.execute(f"PRAGMA index_info(`{idx_name}`)").fetchall(),
                    key=lambda r: r[0],
                )
            ]
            indices[idx_name] = (is_unique, idx_cols)
        fks = sorted(
            (row[2], row[3], row[4], row[5], row[6])
            for row in conn.execute(f"PRAGMA foreign_key_list(`{table}`)").fetchall()
        )
        snapshot[table] = {"columns": cols, "indices": indices, "fks": fks}
    return snapshot


def assert_schema_matches(actual_conn: sqlite3.Connection, expected_version: int, step_label: str) -> None:
    expected_conn = sqlite3.connect(":memory:")
    create_schema(expected_conn, expected_version)
    actual = inspect_schema(actual_conn)
    expected = inspect_schema(expected_conn)
    assert actual.keys() == expected.keys(), (
        f"[{step_label}] table mismatch: actual={sorted(actual)} expected={sorted(expected)}"
    )
    for table in sorted(expected):
        actual_cols = actual[table]["columns"]
        expected_cols = expected[table]["columns"]
        assert actual_cols.keys() == expected_cols.keys(), (
            f"[{step_label}] column names mismatch on `{table}`:\n"
            f"  actual:   {sorted(actual_cols)}\n"
            f"  expected: {sorted(expected_cols)}"
        )
        for col_name, exp_col in expected_cols.items():
            act_col = actual_cols[col_name]
            # Room only checks Column.defaultValue when the entity defines @ColumnInfo(defaultValue);
            # ALTER TABLE ... ADD COLUMN ... NOT NULL requires a SQLite DEFAULT that is absent in CREATE TABLE.
            exp_type, exp_notnull, exp_dflt, exp_pk = exp_col
            act_type, act_notnull, act_dflt, act_pk = act_col
            dflt_ok = True if exp_dflt is None else (act_dflt == exp_dflt)
            assert (act_type, act_notnull, act_pk) == (exp_type, exp_notnull, exp_pk) and dflt_ok, (
                f"[{step_label}] column `{table}.{col_name}` mismatch:\n"
                f"  actual:   {act_col}\n"
                f"  expected: {exp_col}"
            )
        assert actual[table]["indices"] == expected[table]["indices"], (
            f"[{step_label}] indices mismatch on `{table}`:\n"
            f"  actual:   {actual[table]['indices']}\n"
            f"  expected: {expected[table]['indices']}"
        )
        assert actual[table]["fks"] == expected[table]["fks"], (
            f"[{step_label}] foreign keys mismatch on `{table}`:\n"
            f"  actual:   {actual[table]['fks']}\n"
            f"  expected: {expected[table]['fks']}"
        )


def verify_history_upgrade(bodies: dict[tuple[int, int], str], target_version: int) -> None:
    db = sqlite3.connect(":memory:")
    create_schema(db, 9)
    db.execute(
        "INSERT INTO history(id,fid,content,userid,now,title,name,timestamp) "
        "VALUES('123','4','原串正文','PO','now','主串',NULL,100)"
    )
    db.execute(
        "INSERT INTO thread_progress(threadId,page,firstVisibleIndex,scrollOffset,anchorPostId,updatedAt) "
        "VALUES('123',3,8,42,'456',100)"
    )
    run_migration(db, bodies, 9, 10)
    assert_schema_matches(db, 10, "v9->v10 behavior")

    history = queries("HistoryDao")
    actions = queries("PostActionHistoryDao")
    db.execute(history["fillForumName"], {"fid": "4", "name": "综合版1"})
    assert db.execute("SELECT forumName FROM history WHERE id = '123'").fetchone() == ("综合版1",)
    assert db.execute("SELECT scrollOffset,anchorPostId FROM thread_progress").fetchone() == (42, "456")
    for kind, content in [("REPLY", "我的回复关键字"), ("NEW_THREAD", "我的新串关键字")]:
        db.execute(
            """INSERT INTO post_action_history(id,type,threadId,forumId,forumName,cookieHash,threadSummary,content,timestamp)
               VALUES(?,?, '123','4','综合版1','Ki6deii','原串正文',?,200)""",
            (kind, kind, content),
        )
    assert len(db.execute(actions["observe"], {"type": "REPLY", "query": "回复关键字"}).fetchall()) == 1
    assert not db.execute(actions["observe"], {"type": "NEW_THREAD", "query": "回复关键字"}).fetchall()
    db.execute(actions["clear"], {"type": "REPLY"})
    assert db.execute("SELECT count(*) FROM history").fetchone()[0] == 1
    assert db.execute("SELECT type FROM post_action_history").fetchall() == [("NEW_THREAD",)]

    # Keep the same data through v16 and later upgrades. The current query joins reader_progress (v19+).
    for v in range(10, target_version):
        run_migration(db, bodies, v, v + 1)
    position = db.execute(
        "SELECT page,firstVisibleIndex,scrollOffset,anchorPostId FROM thread_progress WHERE threadId = '123'"
    ).fetchone()
    assert position == (3, 8, 42, "456")
    params = {"query": "综合", "limit": 300}
    rows = db.execute(history["observeBrowsing"], params).fetchall()
    assert len(rows) == 1 and rows[0][-1] == 3
    db.execute(
        "INSERT INTO reader_progress(threadId,postId,page,charOffset,poOnly) VALUES('123','789',5,120,0)"
    )
    rows = db.execute(history["observeBrowsing"], params).fetchall()
    assert len(rows) == 1 and rows[0][-1] == 5

    db.execute(history["deleteHistoryById"], {"id": "123"})
    assert db.execute("SELECT count(*) FROM post_action_history").fetchone()[0] == 1
    db.execute(actions["delete"], {"id": "NEW_THREAD"})
    db.execute(actions["resolve"], {"id": "NEW_THREAD", "threadId": "999", "cookieHash": "Ki6deii", "imageUrl": None})
    assert db.execute("SELECT count(*) FROM post_action_history").fetchone()[0] == 0


def verify_v14_to_v15_backfill(bodies: dict[tuple[int, int], str]) -> None:
    db = sqlite3.connect(":memory:")
    create_schema(db, 14)
    db.execute(
        """INSERT INTO subscription_watch(
            threadId,title,poUserHash,source,notifyMode,
            lastReadReplyCount,lastNotifiedReplyCount,lastKnownReplyCount,lastNotifiedReplyId,
            lastActivityAt,lastCheckedAt,nextCheckAt,consecutiveIdleChecks
        ) VALUES
            ('t1','默认跟随','po1','BOOKMARK',1,0,0,0,0,100,100,200,0),
            ('t2','手动覆盖','po2','BOOKMARK',2,0,0,0,0,100,100,200,0)"""
    )
    run_migration(db, bodies, 14, 15)
    assert_schema_matches(db, 15, "v14->v15 backfill")
    rows = db.execute(
        "SELECT threadId, folderUuid, manualOverride FROM subscription_watch ORDER BY threadId"
    ).fetchall()
    assert rows == [("t1", None, 0), ("t2", None, 1)], f"Unexpected v14->v15 backfill rows: {rows}"


def main() -> None:
    target_version = read_target_version()
    module_src = (SOURCE / "di/DatabaseModule.kt").read_text(encoding="utf-8")
    verify_registered_migrations(module_src, target_version)
    bodies = extract_migration_bodies(module_src)

    chain_db = sqlite3.connect(":memory:")
    create_schema(chain_db, 4)
    for v in range(4, target_version):
        run_migration(chain_db, bodies, v, v + 1)
        assert_schema_matches(chain_db, v + 1, f"v{v}->v{v + 1}")

    verify_history_upgrade(bodies, target_version)
    verify_v14_to_v15_backfill(bodies)
    print(
        f"PASS: verified full v4->v{target_version} migration chain "
        f"({target_version - 4} steps), history and reading progress, and v14->v15 backfill."
    )


if __name__ == "__main__":
    main()
