"""Final audit of stopped Phase 3.8 QA files; never opens mymoney.db."""
import hashlib
import itertools
import json
import pathlib
import sqlite3
import subprocess
import tempfile
import uuid

ADB = str(pathlib.Path.home() / 'AppData/Local/Android/Sdk/platform-tools/adb.exe')
OUT = globals().get('RESULT_DIR', pathlib.Path('benchmarks/results/phase38-20261208'))
SIZES = (0, 1000, 10000, 50000, 100000)
LONG_MAX = 2**63 - 1


def adb(*args):
    return subprocess.run([ADB, *args], capture_output=True, check=True)


def java_uuid(text):
    return str(uuid.UUID(bytes=hashlib.md5(text.encode('utf-8')).digest(), version=3))


adb('shell', 'am', 'force-stop', 'com.mymoney.app')
result = []
for size in SIZES:
    with tempfile.TemporaryDirectory(prefix='phase38-final-audit-') as folder:
        target = pathlib.Path(folder) / 'snapshot.db'
        for suffix in ('', '-wal', '-shm'):
            source = f'databases/phase38-baseline-{size}.db{suffix}'
            copy = subprocess.run([ADB, 'exec-out', 'run-as', 'com.mymoney.app', 'cat', source], capture_output=True)
            if not suffix:
                assert copy.returncode == 0, 'Required QA database missing'
            if copy.returncode == 0:
                pathlib.Path(str(target) + suffix).write_bytes(copy.stdout)
        db = sqlite3.connect(target)  # Disposable local copy, original files are only read.
        try:
            assert db.execute('PRAGMA user_version').fetchone()[0] == 3
            assert db.execute('PRAGMA integrity_check').fetchall() == [('ok',)]
            assert not db.execute('PRAGMA foreign_key_check').fetchall()
            accounts = {r[0]: r[1:] for r in db.execute('SELECT id,opening_balance,opening_at,is_active FROM accounts')}
            expected = {java_uuid('com.mymoney.app/default/account/' + key): amount for key, amount in
                        [('salary', 10**9), ('savings', 10**9), ('spending', 10**9), ('cash', 0)]}
            expected[java_uuid('phase38/zero')] = 0
            assert set(accounts) == set(expected)
            for key, opening in expected.items():
                assert accounts[key][0] == opening and accounts[key][1] == 1609459200000
                assert accounts[key][2] == (key != java_uuid('com.mymoney.app/default/account/cash'))
            assert db.execute('SELECT account_setup_complete FROM app_state').fetchone()[0] == 1
            assert db.execute('SELECT COUNT(*) FROM categories').fetchone()[0] == 15
            assert db.execute('SELECT COUNT(*) FROM operation_tombstones').fetchone()[0] == 0
            balances = expected.copy()
            sql = '''SELECT t.id,t.type,t.amount,t.occurred_at,t.note,c.type,
                            e.account_id,e.direction,e.amount
                     FROM transactions t LEFT JOIN categories c ON c.id=t.category_id
                     JOIN ledger_entries e ON e.transaction_id=t.id
                     ORDER BY t.occurred_at,t.created_at,t.id,e.direction'''
            headers = ledger = transfers = income = expense = 0
            for operation, rows in itertools.groupby(db.execute(sql), key=lambda r: r[0]):
                legs = list(rows)
                _, kind, amount, occurred, note, category = legs[0][:6]
                index = int(note.removeprefix('QA seed381 '))
                assert 0 <= index < size and note == f'QA seed381 {index}'
                assert operation == java_uuid(f'phase38/seed381/{size}/{index}')
                assert type(amount) is int and 0 < amount <= LONG_MAX
                assert kind in ('INCOME', 'EXPENSE', 'TRANSFER')
                assert len(legs) == (2 if kind == 'TRANSFER' else 1)
                if kind == 'TRANSFER':
                    transfers += 1
                    assert category is None
                    assert {r[7] for r in legs} == {'IN', 'OUT'}
                    assert len({r[6] for r in legs}) == 2
                else:
                    assert category == kind
                    assert legs[0][7] == ('IN' if kind == 'INCOME' else 'OUT')
                for row in legs:
                    account, direction, value = row[6:]
                    assert value == amount and occurred >= accounts[account][1]
                    balances[account] += value if direction == 'IN' else -value
                    assert 0 <= balances[account] <= LONG_MAX
                if 1794243600000 <= occurred < 1796835600000:  # 10 Nov -> 10 Dec, HCM midnight.
                    if kind == 'INCOME': income += amount
                    if kind == 'EXPENSE': expense += amount
                headers += 1
                ledger += len(legs)
            assert headers == size == db.execute('SELECT COUNT(*) FROM transactions').fetchone()[0]
            assert ledger == db.execute('SELECT COUNT(*) FROM ledger_entries').fetchone()[0]
            assert ledger == size + transfers  # Also excludes orphan ledger rows.
            assert sum(balances.values()) == 3 * 10**9 + max(0, (size - 2) // 5)
            assert all(accounts[key][2] or balance == 0 for key, balance in balances.items())
            raw = json.loads((OUT / f'phase38-results-{size}.json').read_text(encoding='utf-8-sig'))
            assert ledger == raw['before']['physical_ledger_rows'] == raw['after']['physical_ledger_rows']
            assert (income, expense) == (raw['after']['monthly_income'], raw['after']['monthly_expense'])
            result.append(dict(dataset=size, status='PASS', logical_transactions=headers,
                               physical_ledger_rows=ledger, opening_metadata_restored=True,
                               no_probe_or_tombstone=True, host_sqlite_version=sqlite3.sqlite_version))
            print('PASS final QA audit', size, flush=True)
        finally:
            db.close()
(OUT / 'final-qa-integrity.json').write_text(json.dumps(result, indent=2), encoding='utf-8')
