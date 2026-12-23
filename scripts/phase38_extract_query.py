import pathlib
p=pathlib.Path('app/src/main/kotlin/com/mymoney/app/data/local/dao/TransactionDao.kt').read_text(encoding='utf-8-sig')
items=[('observeHistory','PHASE38_HISTORY',False),('hasInvalidLedger','PHASE38_INVALID_LEDGER',True),('observeRecordsForAccount','PHASE38_ACCOUNT_HISTORY',False)]
out='package com.mymoney.app.data.local\n\n// Exact production SQL copied only for actual Android EXPLAIN; do not optimize here.\n'
for method,name,suspended in items:
 prefix=p[:p.index('  '+('suspend fun' if suspended else 'fun')+' '+method+'(')]
 end=prefix.rfind('"""');start=prefix.rfind('"""',0,end)
 out+='internal const val '+name+' = """'+prefix[start+3:end]+'"""\n\n'
pathlib.Path('app/src/androidTest/kotlin/com/mymoney/app/data/local/Phase38Queries.kt').write_text(out,encoding='utf-8')
