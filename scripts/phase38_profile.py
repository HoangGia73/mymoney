import argparse,csv,json,pathlib,re,subprocess,time,sys,statistics
sys.stdout.reconfigure(encoding='utf-8')
ADB=str(pathlib.Path.home()/'AppData/Local/Android/Sdk/platform-tools/adb.exe')
OUT=pathlib.Path('benchmarks/results/phase38-20261208'); OUT.mkdir(parents=True,exist_ok=True)
def adb(*args):return subprocess.check_output([ADB,*map(str,args)],text=True,encoding='utf-8',stderr=subprocess.STDOUT)
def pull(name):
 data=adb('shell','run-as','com.mymoney.app','cat','files/'+name)
 obj=json.loads(data); (OUT/name).write_text(json.dumps(obj,ensure_ascii=False,indent=2),encoding='utf-8'); return obj
parser=argparse.ArgumentParser();parser.add_argument('--ui',action='store_true');parser.add_argument('--journey-only',action='store_true');parser.add_argument('--sizes',nargs='*',type=int,default=[0,1000,10000,50000,100000]); opt=parser.parse_args()
if not opt.ui:
 for n in opt.sizes:
  try: d=pull(f'phase38-results-{n}.json'); print(n,len(d['metrics']),d.get('completed',False),flush=True)
  except subprocess.CalledProcessError: print(n,'not generated yet',flush=True)
else:
 sys.path.insert(0,str(pathlib.Path(__file__).parent));from phase37_ui import tap,tree,texts,amount
 def wait_tap(label):
  deadline=time.monotonic()+90
  while label not in texts():
   if time.monotonic()>deadline:raise RuntimeError('UI did not expose '+label)
   time.sleep(.3)
  tap(label)
 original_tap=tap
 def tap(label):
  deadline=time.monotonic()+90
  while label not in texts():
   if time.monotonic()>deadline:raise RuntimeError('UI did not expose '+label)
   time.sleep(.3)
  original_tap(label)
 for n in opt.sizes:
  result={'dataset':n,'startup':[],'ui_actions':[],'completed':False}; path=OUT/f'ui-{n}.json'
  if opt.journey_only:
   result=json.loads(path.read_text(encoding='utf-8-sig'));assert result['dataset']==n
   for mode in ('process_cold','process_warm_activity_recreate'):
    assert sum(x['mode']==mode for x in result['startup'])==3,'Need six completed startup samples'
   result['ui_actions']=[];result['completed']=False
   for key in ('journey_frames','save_frame_proxy','validation','detail_status'):result.pop(key,None)
  def save():path.write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
  for mode in (() if opt.journey_only else ('process_cold','process_warm_activity_recreate')):
   for sample in range(3):
    if mode=='process_cold':adb('shell','am','force-stop','com.mymoney.app')
    adb('shell','run-as','com.mymoney.app','rm','-f','files/phase38-ui-ready.json',f'files/phase38-frames-{n}.json')
    output=adb('shell','am','start','-W','-f','0x10008000','-n','com.mymoney.app/.Phase38BenchmarkActivity','--ei','dataset',n)
    row={'mode':mode,'sample':sample,'am_output':output}
    for key in ('ThisTime','TotalTime','WaitTime'):
     match=re.search(key+r': (\d+)',output)
     if match:row[key+'_ms']=int(match.group(1))
    deadline=time.monotonic()+180
    while True:
     try:
      ready=json.loads(adb('shell','run-as','com.mymoney.app','cat','files/phase38-ui-ready.json'))
      assert ready['dataset']==n;row.update(ready);break
     except (subprocess.CalledProcessError,json.JSONDecodeError):
      if time.monotonic()>deadline:raise RuntimeError(f'No data frame for {n}')
      time.sleep(.2)
    result['startup'].append(row);save()
    adb('shell','input','keyevent','4');time.sleep(.5)
    deadline=time.monotonic()+15
    while True:
     try: frame=pull(f'phase38-frames-{n}.json');break
     except subprocess.CalledProcessError:
      if time.monotonic()>deadline:raise RuntimeError('No onStop frame file')
      time.sleep(.2)
    result.setdefault('startup_frames',[]).append(frame);save()
  (OUT/f'meminfo-{n}.txt').write_text(adb('shell','dumpsys','meminfo','com.mymoney.app'),encoding='utf-8')
  # One bounded interaction journey; wall times include adb + uiautomator, not pure UI latency.
  adb('shell','run-as','com.mymoney.app','rm','-f',f'files/phase38-frames-{n}.json')
  adb('shell','am','start','-W','-f','0x10008000','-n','com.mymoney.app/.Phase38BenchmarkActivity','--ei','dataset',n);time.sleep(2);tree()
  adb('shell','dumpsys','gfxinfo','com.mymoney.app','reset')
  def action(name,fn):
   begin=time.monotonic();fn();result['ui_actions'].append({'action':name,'host_wall_ms_including_automation':(time.monotonic()-begin)*1000});save()
  action('wallet',lambda:tap('Ví tiền'));action('statistics',lambda:tap('Thống kê'))
  current_cycle=next(x for x in texts() if re.fullmatch(r'\d{2}/\d{2}/\d{4} – \d{2}/\d{2}/\d{4}',x))
  action('cycle_selector',lambda:tap(current_cycle))
  deadline=time.monotonic()+30
  while True:
   choices=list(dict.fromkeys(x for x in texts() if re.fullmatch(r'\d{2}/\d{2}/\d{4} – \d{2}/\d{2}/\d{4}',x)))
   if len(choices)>1:break
   if time.monotonic()>deadline:raise RuntimeError('Cycle picker did not expose a previous cycle')
   time.sleep(.3)
  action('previous_cycle',lambda:tap(choices[1]))
  action('home',lambda:tap('Trang chủ'))
  for _ in range(6):
   if 'Xem tất cả' in texts():break
   adb('shell','input','swipe',540,1800,540,600,300)
  action('history',lambda:tap('Xem tất cả'))
  action('history_scroll',lambda:[adb('shell','input','swipe',540,1800,540,700,350) for _ in range(4)])
  if n:
   visible=[s for s in texts() if s.startswith('QA seed381') and ' · ' not in s]
   if visible:
    action('transaction_detail',lambda:tap(visible[0]));adb('shell','input','keyevent','4')
   else:result['detail_status']='NOT MEASURED: no note row visible after scroll'
  else:result['detail_status']='NOT APPLICABLE: empty dataset'
  action('open_add',lambda:tap('Thêm'));tap('Thu nhập');amount('1');tap('Chọn tài khoản');tap('Techcombank');tap('Chọn danh mục');tap('Lương')
  # Fill ASCII probe note using the actual form edit field.
  import xml.etree.ElementTree as E
  nodes=[x for x in tree().iter('node') if x.get('class')=='android.widget.EditText']
  note=nodes[-1];x1,y1,x2,y2=map(int,re.findall(r'\d+',note.get('bounds')))
  adb('shell','input','tap',(x1+x2)//2,(y1+y2)//2);adb('shell','input','text','phase38-ui-probe');adb('shell','input','keyevent','4')
  button=[x for x in tree().iter('node') if x.get('text')=='Lưu giao dịch'][-1]
  rect=','.join(re.findall(r'\d+',button.get('bounds')))
  adb('shell','run-as','com.mymoney.app','rm','-f',f'files/phase38-save-frame-{n}.json')
  adb('shell','am','start','-f','0x20000000','-n','com.mymoney.app/.Phase38BenchmarkActivity','--es','saveRect',rect)
  action('save_probe',lambda:tap('Lưu giao dịch'))
  deadline=time.monotonic()+120
  while 'Lịch sử giao dịch' not in texts():
   if time.monotonic()>deadline:raise RuntimeError('save failed')
   time.sleep(.2)
  deadline=time.monotonic()+120
  while True:
   try: result['save_frame_proxy']=pull(f'phase38-save-frame-{n}.json');break
   except subprocess.CalledProcessError:
    if time.monotonic()>deadline:raise RuntimeError('No updated overview frame')
    time.sleep(.3)
  action('refresh_home_after_save',lambda:tap('Trang chủ'))
  adb('shell','input','keyevent','4');time.sleep(.5)
  deadline=time.monotonic()+15
  while True:
   try: result['journey_frames']=pull(f'phase38-frames-{n}.json');break
   except subprocess.CalledProcessError:
    if time.monotonic()>deadline:raise RuntimeError('No journey frame file')
    time.sleep(.2)
  save()
  runner='com.mymoney.app.test/com.mymoney.app.data.local.DatabaseTestRunner'
  validation=adb('shell','am','instrument','-w','-r','-e','class','com.mymoney.app.data.local.Phase38UiAuditTest','-e','phase38Size',n,runner)
  (OUT/f'ui-audit-{n}.txt').write_text(validation,encoding='utf-8')
  assert 'OK (1 test)' in validation,validation
  result['validation']=pull(f'phase38-ui-validation-{n}.json');result['completed']=True;save();print('UI profiling + integrity PASS',n,flush=True)
