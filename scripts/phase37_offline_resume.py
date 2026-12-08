from phase37_ui import *
initial=adb('shell','settings','get','global','airplane_mode_on').strip()
try:
 adb('shell','cmd','connectivity','airplane-mode','enable'); adb('shell','input','keyevent','4'); time.sleep(.5)
 tap('Ăn uống'); tap('Chỉnh sửa'); amount('80000'); tap('Lưu giao dịch'); time.sleep(.5)
 assert audit()==([('INCOME',100000),('EXPENSE',80000)],2)
 print('PASS offline edit',flush=True)
 tap('Xóa'); tap('Xóa'); time.sleep(.5)
 assert audit()==([('INCOME',100000)],1)
 print('PASS offline delete',flush=True)
 tap('Thêm'); tap('Chuyển tiền'); amount('20000'); tap('Chọn tài khoản'); tap('Techcombank tích lũy'); tap('Lưu giao dịch'); time.sleep(.5)
 assert audit()==([('INCOME',100000),('TRANSFER',20000)],3)
 print('PASS offline transfer atomic structure',flush=True)
 adb('shell','am','force-stop','com.mymoney.app'); adb('shell','am','start','-n','com.mymoney.app/.FinancialQaActivity'); time.sleep(3)
 assert audit()==([('INCOME',100000),('TRANSFER',20000)],3)
 print('PASS offline close/reopen persistence',flush=True)
finally:
 adb('shell','cmd','connectivity','airplane-mode','enable' if initial=='1' else 'disable')
 print('Network restored',flush=True)
