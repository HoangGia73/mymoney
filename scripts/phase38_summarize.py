import csv,json,math,pathlib,statistics
P=pathlib.Path('benchmarks/results/phase38-20261208')
def quantile(values,q):return sorted(values)[math.ceil(q*len(values))-1]
targets={'dashboard_snapshot':300,'history_latest_250':200,'history_search':300,'create_income':150,'create_expense':150,'edit_transaction':200,'delete_transaction':200,'transfer':200,'monthly_statistics':300,'yearly_statistics':500}
rows=[];resources=[];startups=[];frames=[]
for path in sorted(P.glob('phase38-results-*.json')):
 d=json.loads(path.read_text(encoding='utf-8-sig'))
 if not d.get('completed',False):
  print('Skipping incomplete backend dataset',d['dataset']);continue
 for m in d['metrics']:
  t=m['samples_ms'];target=targets.get(m['operation']) if d['dataset']==50000 else None;p95=quantile(t,.95)
  rows.append(dict(dataset=d['dataset'],operation=m['operation'],n=len(t),min_ms=min(t),median_ms=statistics.median(t),p95_ms=p95,max_ms=max(t),target_p95_ms=target,status=('MET' if p95<=target else 'ABOVE_TARGET') if target and d['dataset']==50000 else 'REFERENCE_ONLY',median_query_count=statistics.median(m['query_counts']),median_process_cpu_ms=statistics.median(m['cpu_ms']),gc_events=sum(m['gc_counts']),observed_heap_endpoint_max_bytes=max(m['heap_endpoint_bytes'])))
 resources.append(dict(dataset=d['dataset'],completed=d.get('completed',False),logical_transactions=d['before']['logical_transactions'],physical_ledger_rows=d['before']['physical_ledger_rows'],db_bytes=d.get('db_bytes'),wal_bytes=d.get('wal_bytes'),pss_kb=d.get('pss_kb')))
for path in sorted(P.glob('ui-*.json')):
 if path.name.startswith('ui-audit'):continue
 d=json.loads(path.read_text(encoding='utf-8-sig'))
 if not d.get('completed',False):
  print('Skipping incomplete UI dataset',d['dataset']);continue
 for mode in ('process_cold','process_warm_activity_recreate'):
  values=[x for x in d['startup'] if x['mode']==mode]
  for metric in ('ThisTime_ms','TotalTime_ms','activity_create_to_data_frame_ms'):
   t=[x[metric] for x in values if metric in x]
   if t:startups.append(dict(dataset=d['dataset'],mode=mode,metric=metric,n=len(t),min_ms=min(t),median_ms=statistics.median(t),max_ms=max(t),p95_ms='NOT_ESTIMATED_N3'))
 if 'journey_frames' in d:
  v=d['journey_frames'];t=[x/1e6 for x in v['frame_total_ns'] if x>=0]
  if t:frames.append(dict(dataset=d['dataset'],n=len(t),median_ms=statistics.median(t),p95_ms=quantile(t,.95),max_ms=max(t),above_16_67_ms=sum(x>16.67 for x in t),callback_metrics_dropped=v['metrics_dropped']))
def write(name,values):
 if values:
  with (P/name).open('w',newline='',encoding='utf-8') as f:
   w=csv.DictWriter(f,values[0].keys());w.writeheader();w.writerows(values)
write('latency-summary.csv',rows);write('resources-summary.csv',resources);write('startup-summary.csv',startups);write('frame-summary.csv',frames)
print('latency rows',len(rows),'datasets',len(resources),'startup rows',len(startups),'frame rows',len(frames))

diagnostics=[]
for f in sorted(P.glob('phase38-account-detail-*.json')):
 d=json.loads(f.read_text(encoding='utf-8-sig'));t=d['samples_ms']
 diagnostics.append(dict(dataset=d['dataset'],operation='account_detail_read_model',n=len(t),history_rows=d['history_rows'],query_callback=False,min_ms=min(t),median_ms=statistics.median(t),p95_ms=quantile(t,.95),max_ms=max(t)))
for f in sorted(P.glob('phase38-components-*.json')):
 d=json.loads(f.read_text(encoding='utf-8-sig'))
 for m in d['metrics']:
  t=m['samples_ms'];diagnostics.append(dict(dataset=d['dataset'],operation=m['operation'],n=len(t),history_rows='',query_callback=False,min_ms=min(t),median_ms=statistics.median(t),p95_ms=quantile(t,.95),max_ms=max(t)))
write('diagnostic-summary.csv',diagnostics)
