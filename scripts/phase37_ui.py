import sys
sys.stdout.reconfigure(encoding='utf-8')
import subprocess,time,re,xml.etree.ElementTree as E,pathlib
ADB=str(pathlib.Path.home()/'AppData/Local/Android/Sdk/platform-tools/adb.exe')
def adb(*args): return subprocess.check_output([ADB,*map(str,args)],text=True,encoding="utf-8",stderr=subprocess.STDOUT)
def tree():
 adb('shell','uiautomator','dump','/sdcard/phase37-ui.xml')
 return E.fromstring(adb('shell','cat','/sdcard/phase37-ui.xml'))
def tap(text):
 root=tree(); matches=[n for n in root.iter('node') if n.get('text')==text]
 if not matches: raise RuntimeError('Missing '+text+' in '+str([n.get('text') for n in root.iter('node') if n.get('text')]))
 n=matches[-1]; x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds'))); adb('shell','input','tap',(x1+x2)//2,(y1+y2)//2); time.sleep(1)
def texts(): return [n.get('text') for n in tree().iter('node') if n.get('text')]
def amount(n):
 nodes=[]
 for _ in range(10):
  nodes=[x for x in tree().iter('node') if x.get('class')=='android.widget.EditText']
  if nodes: break
  time.sleep(.5)
 assert nodes, 'Editor did not load'
 x1,y1,x2,y2=map(int,re.findall(r'\d+',nodes[0].get('bounds')))
 adb('shell','input','tap',(x1+x2)//2,(y1+y2)//2); adb('shell','input','keyevent','123'); adb('shell','input','keyevent',*(['67']*22)); adb('shell','input','text',n); adb('shell','input','keyevent','4')
if __name__=='__main__':
 print('\n'.join(texts()))

def audit():
 import tempfile,sqlite3
 with tempfile.TemporaryDirectory(prefix='phase37-ui-') as directory:
  path=pathlib.Path(directory)/'qa.db'
  for suffix in ('','-wal','-shm'):
   result=subprocess.run([ADB,'exec-out','run-as','com.mymoney.app','cat','databases/phase37-ui-qa.db'+suffix],capture_output=True)
   if result.returncode==0: pathlib.Path(str(path)+suffix).write_bytes(result.stdout)
  db=sqlite3.connect(path)
  assert db.execute('pragma integrity_check').fetchone()[0]=='ok'
  assert not db.execute('pragma foreign_key_check').fetchall()
  rows=db.execute('select type,amount from transactions order by created_at,id').fetchall()
  legs=db.execute('select count(*) from ledger_entries').fetchone()[0]
  db.close()
  return rows,legs
