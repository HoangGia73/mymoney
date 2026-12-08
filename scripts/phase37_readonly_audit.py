import pathlib,subprocess,tempfile,sqlite3
adb=str(pathlib.Path.home()/'AppData/Local/Android/Sdk/platform-tools/adb.exe')
with tempfile.TemporaryDirectory(prefix='phase37-readonly-') as folder:
 path=pathlib.Path(folder)/'snapshot.db'
 for suffix in ('','-wal','-shm'):
  r=subprocess.run([adb,'exec-out','run-as','com.mymoney.app','cat','databases/mymoney.db'+suffix],capture_output=True)
  if r.returncode==0: pathlib.Path(str(path)+suffix).write_bytes(r.stdout)
 db=sqlite3.connect(path)
 assert db.execute('pragma integrity_check').fetchone()[0]=='ok'
 assert not db.execute('pragma foreign_key_check').fetchall()
 accounts={row[0]:[row[1],row[2],row[3]] for row in db.execute('select id,opening_balance,opening_at,is_active from accounts')}
 balances={key:row[0] for key,row in accounts.items()}
 assert all(n>=0 for n in balances.values())
 headers=db.execute('select id,type,amount,category_id,occurred_at from transactions order by occurred_at,created_at,id').fetchall()
 for id,kind,amount,category,occurred in headers:
  assert kind in ('INCOME','EXPENSE','TRANSFER','ADJUSTMENT')
  assert isinstance(amount,int) and amount>0
  if kind in ('TRANSFER','ADJUSTMENT'): assert category is None
  legs=db.execute('select account_id,direction,amount from ledger_entries where transaction_id=?',(id,)).fetchall()
  assert len(legs)==(2 if kind=='TRANSFER' else 1)
  if kind=='TRANSFER': assert {d for _,d,_ in legs}=={'IN','OUT'} and len({a for a,_,_ in legs})==2
  if kind in ('INCOME','EXPENSE'):
   assert legs[0][1]==('IN' if kind=='INCOME' else 'OUT')
   assert db.execute('select type from categories where id=?',(category,)).fetchone()[0]==kind
  for account,direction,n in legs:
   assert n==amount and direction in ('IN','OUT') and occurred>=accounts[account][1]
   balances[account]+=n if direction=='IN' else -n
   assert 0<=balances[account]<=2**63-1
 assert sum(balances.values())<=2**63-1
 assert all(accounts[a][2] or n==0 for a,n in balances.items())
 assert db.execute('select count(*) from ledger_entries e where not exists(select 1 from transactions t where t.id=e.transaction_id)').fetchone()[0]==0
 print('PASS read-only production snapshot: SQLite/FK/header/ledger/category/current/history/archived integrity; no financial values exported')
 db.close()
