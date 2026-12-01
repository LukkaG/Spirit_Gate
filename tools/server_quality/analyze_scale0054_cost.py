"""Compara três pares end-to-end sem misturar histogramas antigos e alinhados."""
import argparse
import json
from pathlib import Path
from scale_acceptance import histogram_delta as legacy_delta, bounds as legacy_bounds
from scale0054 import histogram_delta, histogram_gate
from scale_methodology import boundary_edges


def interval(counts, percentile):
    rank = (sum(counts)*percentile+99)//100
    if sum(counts) < (100 if percentile == 99 else 20):
        return None
    edges = boundary_edges()
    for i, count in enumerate(counts):
        rank -= count
        if rank <= 0: return edges[i], edges[i+1]


def window(path):
    rows=[json.loads(line) for line in path.read_text(encoding='utf-8').splitlines()]
    start=next(r['data'] for r in rows if r['type']=='measurementStart')
    end=next(r['data'] for r in rows if r['type']=='measurementEnd')
    config=next(r['data'] for r in rows if r['type']=='config')
    return config, start, end


def analyze(folder):
    pairs=[]
    for replica in (1,2,3):
        old, a, b=window(folder/f'{replica}-legacy/samples.jsonl')
        new, c, d=window(folder/f'{replica}-aligned-observed/samples.jsonl')
        if any(old[k]!=new[k] for k in ('players','warmup','seconds','hz','actions','behavior','profiles')):
            raise ValueError('Perfis/cargas diferentes no controle de custo')
        if old['serverPid']==new['serverPid']:
            raise ValueError('Par requer JVMs distintas')
        metrics={}
        for metric in ('owner','captureSeat0','captureSeat1','codecSeat0','codecSeat1','schedulerLag'):
            counts=histogram_delta(c[metric],d[metric])
            baseline=legacy_bounds(legacy_delta(a[metric],b[metric],concurrent_snapshots=True),.99)
            actual=interval(counts,99)
            metrics[metric]=dict(legacyP99IntervalNs=baseline,alignedP99IntervalNs=actual,
                legacyMeanNs=(b[metric]['totalNs']-a[metric]['totalNs'])/(b[metric]['count']-a[metric]['count']),
                alignedMeanNs=(d[metric]['totalNs']-c[metric]['totalNs'])/(d[metric]['count']-c[metric]['count']))
            metrics[metric]['meanDeltaNs']=metrics[metric]['alignedMeanNs']-metrics[metric]['legacyMeanNs']
            if metric=='owner':
                lower=baseline[0]+max(baseline[0]*.1,500000)
                upper=baseline[1]+max(baseline[1]*.1,500000)
                metrics[metric]['relativeGate']=(True if actual and actual[1]-1<=lower else
                                               False if actual and actual[0]>upper else None)
        pairs.append(dict(replica=replica,serverPids=[old['serverPid'],new['serverPid']],metrics=metrics,
            processCpuDeltaNs=(d['processCpuNs']-c['processCpuNs'])-(b['processCpuNs']-a['processCpuNs']),
            ownerAllocationDeltaBytes=(d['ownerAllocatedBytes']-c['ownerAllocatedBytes'])-(b['ownerAllocatedBytes']-a['ownerAllocatedBytes'])))
    gates=[p['metrics']['owner']['relativeGate'] for p in pairs]
    return dict(diagnosticOnly=True,comparison='same workload/classes, legacy observer off vs aligned observer on',
                pairs=pairs,relativeOwnerGate=False if False in gates else None if None in gates else True,
                instrumentDefinitive=False,
                limitation='Gate relativo existente; não prova equivalência entre campanhas/ambientes nem elimina gates absolutos ou cobertura.')


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('folder',type=Path)
    args=parser.parse_args();print(json.dumps(analyze(args.folder),indent=2))
