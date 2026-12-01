"""Relaciona capturas diagnósticas v2 e GC/JIT por intervalos JFR, sem concluir causalidade."""
import argparse
from datetime import datetime
from fractions import Fraction
import json
from pathlib import Path
import re
import subprocess


def instant_ns(value):
    match=re.fullmatch(r'(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d+))?(Z|[+-]\d\d:\d\d)',value)
    if not match: raise ValueError('Instante JFR desconhecido')
    stamp=datetime.fromisoformat(match[1]+match[3].replace('Z','+00:00'))
    return int(stamp.timestamp())*1_000_000_000+int((match[2] or '').ljust(9,'0')[:9] or '0')


def duration_ns(value):
    match=re.fullmatch(r'PT([0-9.]+)S',value)
    if not match: raise ValueError('Duração JFR desconhecida')
    return int(Fraction(match[1])*1_000_000_000)


def analyze(events, measured_start, measured_end):
    captures=[];contexts=[]
    for row in events:
        kind,value=row['type'],row['values']
        if kind=='spiritgate.CaptureOverflow':raise ValueError('Observador temporal excedido')
        if kind=='spiritgate.Capture':
            if value.get('instrumentVersion')!='capture-cpu-bracket-v2':raise ValueError('CPU/parede exigem observador v2')
            if value['startNs']>=measured_start and value['endNs']<=measured_end:captures.append(value)
        elif kind in ('jdk.GCPhasePause','jdk.Compilation'):
            start=instant_ns(value['startTime']);contexts.append(dict(kind=kind,startNs=start,endNs=start+duration_ns(value['duration'])))
    peaks=[]
    for capture in captures:
        wall=capture['endNs']-capture['startNs']
        if wall<=1_000_000:continue
        anchor=instant_ns(capture['startTime'])
        offset=(anchor-capture['jfrBeginAfterNs'],anchor-capture['jfrBeginBeforeNs'])
        interval=(capture['startNs']+offset[0],capture['endNs']+offset[1])
        cpu=None if capture['cpuStartNs']<0 else capture['cpuEndNs']-capture['cpuStartNs']
        cpu_wall=(capture['cpuEndBeforeNs']-capture['cpuStartAfterNs'],capture['cpuEndAfterNs']-capture['cpuStartBeforeNs'])
        peaks.append(dict(participant=capture['participant'],cycle=capture['ownerCycle'],captureWallNs=wall,
            captureIntervalEpochNs=interval,cpuDeltaNs=cpu,cpuWallIntervalNs=cpu_wall,
            nonCpuIntervalNs=None if cpu is None else [max(0,cpu_wall[0]-cpu),max(0,cpu_wall[1]-cpu)],
            overlappingEvents=[e for e in contexts if e['startNs']<interval[1] and e['endNs']>interval[0]]))
    return dict(diagnosticOnly=True,captureCount=len(captures),peaksAbove1ms=peaks,
                contextEventCountWholeRecording=len(contexts),preemptionEvidence='OS scheduler trace unavailable; wall-minus-CPU is not attribution',
                causalConclusion='NOT_ESTABLISHED; temporal overlap is association, not a proof of causality')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('folder',type=Path);parser.add_argument('--jfr',default='jfr')
    args=parser.parse_args();results={}
    for path in sorted(args.folder.glob('*.jfr')):
        raw=path.with_suffix('.events.json')
        with raw.open('x',encoding='utf-8') as stream:
            subprocess.run([args.jfr,'print','--json','--events','spiritgate.Capture,spiritgate.CaptureOverflow,jdk.GCPhasePause,jdk.Compilation',str(path)],stdout=stream,check=True,timeout=60)
        result=json.loads(path.with_suffix('.json').read_text(encoding='utf-8'))
        start=result['measurementStartNano']
        results[path.stem]=analyze(json.loads(raw.read_text(encoding='utf-8'))['recording']['events'],start,start+result['measuredSeconds']*1_000_000_000)
    print(json.dumps(results,indent=2))
