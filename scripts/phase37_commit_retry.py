from phase37_ui import *
adb('shell','input','swipe',540,1800,540,800,350)
print('\n'.join(texts()))
tap('Lưu giao dịch'); time.sleep(.5)
assert 'Lịch sử giao dịch' in texts()
assert audit()==([('INCOME',100000),('TRANSFER',20000),('EXPENSE',1000)],4)
print('PASS retry after writer contention: committed once, loading released',flush=True)
