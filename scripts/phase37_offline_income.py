from phase37_ui import *
initial=adb('shell','settings','get','global','airplane_mode_on').strip()
before=audit()
try:
 adb('shell','cmd','connectivity','airplane-mode','enable')
 adb('shell','am','force-stop','com.mymoney.app')
 adb('shell','am','start','-n','com.mymoney.app/.FinancialQaActivity')
 time.sleep(3); tree(); tap('Thêm'); tap('Thu nhập'); amount('1'); tap('Chọn tài khoản'); tap('Techcombank'); tap('Chọn danh mục'); tap('Lương'); tap('Lưu giao dịch')
 for _ in range(5):
  if 'Lịch sử giao dịch' in texts(): break
  time.sleep(.5)
 else: raise AssertionError('Income did not commit')
 assert audit()==(before[0]+[('INCOME',1)],before[1]+1)
 adb('shell','am','force-stop','com.mymoney.app'); adb('shell','am','start','-n','com.mymoney.app/.FinancialQaActivity'); time.sleep(3)
 assert audit()==(before[0]+[('INCOME',1)],before[1]+1)
 print('PASS offline 1 VND income and restart persistence',flush=True)
finally:
 adb('shell','cmd','connectivity','airplane-mode','enable' if initial=='1' else 'disable')
 print('Network restored',flush=True)
