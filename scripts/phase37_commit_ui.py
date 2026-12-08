from phase37_ui import *
time.sleep(2)
tap('Thêm'); amount('2000'); tap('Chọn tài khoản'); tap('Techcombank'); tap('Chọn danh mục'); tap('Ăn uống')
adb('shell','run-as','com.mymoney.app','rm','-f','files/phase37-lock-ready')
adb('shell','am','start','-f','0x20000000','-n','com.mymoney.app/.FinancialQaActivity','--ez','holdWrite','true')
try:
 for _ in range(40):
  try:
   if 'ready' in adb('shell','run-as','com.mymoney.app','cat','files/phase37-lock-ready'): break
  except subprocess.CalledProcessError: pass
  time.sleep(.2)
 else: raise RuntimeError('writer lock not acquired')
 tap('Lưu giao dịch'); time.sleep(.5)
 state=texts(); assert 'Lịch sử giao dịch' not in state
 if 'Đang lưu…' not in state:
  adb('shell','input','swipe',540,1800,540,800,350)
  assert 'Không thể truy cập cơ sở dữ liệu cục bộ.' in texts()
 assert audit()==([('INCOME',100000),('TRANSFER',20000),('EXPENSE',1000)],4)
 print('PASS UI loading before commit: no success/no partial posting',flush=True)
finally:
 adb('shell','run-as','com.mymoney.app','touch','files/phase37-release')
time.sleep(1)
if 'Lịch sử giao dịch' not in texts():
 adb('shell','input','swipe',540,1800,540,800,350)
 assert 'Không thể truy cập cơ sở dữ liệu cục bộ.' in texts()
 tap('Lưu giao dịch'); time.sleep(1)
 assert 'Lịch sử giao dịch' in texts()
assert audit()==([('INCOME',100000),('TRANSFER',20000),('EXPENSE',1000),('EXPENSE',2000)],5)
print('PASS UI success after commit and loading released',flush=True)
