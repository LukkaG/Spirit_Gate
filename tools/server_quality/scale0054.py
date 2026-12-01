"""Oráculo diagnóstico 005.4. Falta de prova nunca concede aceite de campanha."""
from collections import defaultdict
from scale_methodology import boundary_edges

VERSION = 'scale0054-v1'
MINIMUM = {95: 20, 99: 100}


def clock_interval(row):
    """Offset servidor-gerador limitado pelo roundtrip do pipe, sem presumir relógio comum."""
    before, after, server = row['generatorBeforeNs'], row['generatorAfterNs'], row['data']['serverNs']
    if not all(type(v) is int for v in (before, after, server)) or after < before:
        raise ValueError('Comprovante de relógio inválido')
    return server-after, server-before


def histogram_delta(start, end):
    for value in (start, end):
        if (value.get('format') != 'contract-boundary-v1' or tuple(value.get('edges', ())) != boundary_edges()
                or len(value.get('histogram', ())) != 253
                or any(type(n) is not int or n < 0 for n in value['histogram'])):
            raise ValueError('Histograma incompatível')
    counts = [b-a for a, b in zip(start['histogram'], end['histogram'], strict=True)]
    if min(counts) < 0:
        raise ValueError('Histograma regrediu')
    return counts


def histogram_gate(counts, percentile, limit, strict=False):
    if sum(counts) < MINIMUM[percentile]:
        return None
    rank = (sum(counts)*percentile+99)//100
    edges = boundary_edges()
    for i, count in enumerate(counts):
        rank -= count
        if rank <= 0:
            if (edges[i+1] <= limit if strict else edges[i+1] <= limit+1):
                return True
            if (edges[i] >= limit if strict else edges[i] > limit):
                return False
            return None


def quantile_gate(values, percentile, limit, strict=False):
    if len(values) < MINIMUM[percentile]:
        return None
    value = sorted(values)[(len(values)*percentile+99)//100-1]
    return value < limit if strict else value <= limit


def identity(row):
    return tuple(row[k] for k in ('authority', 'context', 'generation', 'participant', 'destinationGeneration'))


def analyze(rows):
    """Preserva falhas/episódios e agrupa apenas dentro desta JVM, perfil, fase e métrica."""
    config = next(r['data'] for r in rows if r['type'] == 'config')
    if config['instrument'] != VERSION:
        raise ValueError('Versão desconhecida')
    observation = next(r['data'] for r in rows if r['type'] == 'observations')
    missing, failures, episodes = [], [], []
    if any(r['data'].get('failure') for r in rows if isinstance(r.get('data'), dict)):
        failures.append('SERVER_FAILURE')
    if observation.get('version') != 'scale-observation-v1' or observation.get('overflow') is not False:
        missing.append('OBSERVATION_MISSING_OR_OVERFLOW')
    samples = observation.get('rows', [])
    clocks = [r for r in rows if r['type'] in ('clockBefore', 'clockAfter')]
    intervals = [clock_interval(r) for r in clocks]
    # Envelope das âncoras; skew e deriva observada são reportados, não subtraídos de durações.
    offset = (min((x[0] for x in intervals), default=0), max((x[1] for x in intervals), default=0))
    if len(intervals) != config['episodesPlanned']*2:
        missing.append('CLOCK_PROOFS_INCOMPLETE')
    pooled = defaultdict(list)
    global_gates = {}
    starts = [r['data'] for r in rows if r['type'] == 'measurementStart']
    ends = [r['data'] for r in rows if r['type'] == 'measurementEnd']
    if len(starts) != 1 or len(ends) != 1:
        missing.append('GLOBAL_WINDOW_MISSING')
    else:
        for metric, limit, strict in (('owner', 33_333_000, True), ('schedulerLag', 3_330_000, False)):
            global_gates[metric] = histogram_gate(histogram_delta(starts[0][metric], ends[0][metric]), 99, limit, strict)
        streak_start, streak_end = starts[0].get('lagStreaksOverTick'), ends[0].get('lagStreaksOverTick')
        global_gates['lagStreaks'] = None if streak_start is None or streak_end is None else streak_end == streak_start
        if any(v is False for v in global_gates.values()): failures.append('GLOBAL_GATE_FAILED')
        if any(v is None for v in global_gates.values()): missing.append('GLOBAL_GATE_INCONCLUSIVE')
        if any(ends[0].get(key,0)>starts[0].get(key,0) for key in
               ('writeTimeouts','negotiationTimeouts','bootstrapTimeouts')):
            failures.append('UNEXPECTED_TRANSPORT_TIMEOUT')
    for record in (r['data'] for r in rows if r['type'] == 'episode'):
        ep_missing, ep_failures, peers = [], [], record['peers']
        if len(peers) != 2 or any('identity' not in p or 'activatedNs' not in p for p in peers):
            missing.append('EPISODE_IDENTITY_OR_BARRIER_MISSING')
            episodes.append(dict(episode=record['episode'], peers=peers, status='INCONCLUSIVE'))
            continue
        keys = {identity(p['identity']) for p in peers}
        if (len(keys) != 2 or len({k[3] for k in keys}) != 2 or len({k[0] for k in keys}) != 1
                or any(type(v) is not int or v < 1 for k in keys for v in k[1:])):
            raise ValueError('C2 exige dois participantes distintos e identidades válidas')
        selected = [s for s in samples if identity(s) in keys]
        losses = [s for s in selected if s['kind'] == 'loss']
        adverse = [p for p in peers if p['targetProfile'] in ('P', 'R')]
        activation_upper = max(p['activatedNs'] for p in peers)+offset[1]
        debts = {}
        for p in adverse:
            k = identity(p['identity'])
            debt_rows = [s for s in selected if identity(s) == k and s['kind'] == 'delivery'
                         and s['durationNs'] > activation_upper and s['value'] > 0]
            if debt_rows:
                # A dívida anterior ao isolamento deve permanecer identificável, sem renovar D.
                debts[k] = min(s['durationNs'] for s in debt_rows)
            else:
                ep_missing.append('LIVE_DEBT_NOT_PROVEN')
            lost = [s for s in losses if identity(s) == k]
            if len(lost) != 1:
                ep_missing.append('INDIVIDUAL_ISOLATION_NOT_PROVEN')
            elif lost[0]['reason'] != 'DEADLINE':
                ep_failures.append('UNEXPECTED_ISOLATION_REASON')
            elif k in debts and lost[0]['atNs'] < debts[k]+5_000_000_000:
                ep_failures.append('ISOLATION_BEFORE_D_PLUS_5S')
        pressure_start = max(debts.values(), default=activation_upper)
        pressure_end = min((s['atNs'] for s in losses), default=min(p['closedNs'] for p in peers)+offset[0])
        counts = {}
        for peer in peers:
            key = identity(peer['identity']); profile = peer['targetProfile']
            if peer.get('warmupSnapshots', 0) < 2 or peer['activatedNs']-peer['bootstrapNs'] < 10_000_000_000:
                ep_missing.append('HEALTHY_WARMUP_NOT_PROVEN')
            warmup_delivery = [s for s in selected if identity(s)==key and s['kind']=='delivery'
                               and s['atNs'] < peer['activatedNs']+offset[0]]
            if not warmup_delivery or max(warmup_delivery,key=lambda s:s['atNs'])['value'] != 0:
                ep_missing.append('WARMUP_DEBT_CLEAR_NOT_PROVEN')
            if profile in ('N', 'L') and (any(identity(s) == key for s in losses) or peer.get('error')):
                ep_failures.append('HEALTHY_LOSS')
            for metric in ('capture', 'codec'):
                values = [s['durationNs'] for s in selected if identity(s) == key and s['kind'] == metric
                          and s['atNs'] >= max(pressure_start, activation_upper)
                          and s['atNs']+s['durationNs'] < pressure_end]
                counts[profile+':'+str(key)+':'+metric] = len(values)
                unit = 'serial_adverse' if profile in ('P', 'R') else str((record['episode'], key))
                pooled[(profile, 'pressure_live' if adverse else 'steady', metric, unit)].extend(values)
                # Cobertura pode ser serial, mas uma falha individual coberta nunca desaparece.
                if quantile_gate(values, 99, 1_000_000 if metric == 'capture' else 2_000_000) is False:
                    ep_failures.append('INDIVIDUAL_METRIC_FAILED')
                if metric == 'capture' and quantile_gate(values, 95, 500_000) is False:
                    ep_failures.append('INDIVIDUAL_METRIC_FAILED')
            if adverse and profile in ('N', 'L'):
                continued = [s for s in selected if identity(s) == key and s['kind'] == 'capture'
                             and s['atNs'] > pressure_end]
                if not continued:
                    ep_missing.append('CONTINUITY_NOT_PROVEN')
                progress = [p for p in peer.get('progress', []) if p['atNs']+offset[0] > pressure_end]
                receipts = [s['value'] for s in selected if identity(s) == key and s['kind'] == 'receiptProgress'
                            and s['atNs'] > pressure_end]
                if (len(progress) < 2 or progress[-1]['snapshots'] <= progress[0]['snapshots']
                        or progress[-1]['commands'] <= progress[0]['commands']
                        or len(receipts) < 2 or max(receipts) <= min(receipts)):
                    ep_missing.append('APPLICATION_CONTINUITY_NOT_PROVEN')
        same_cycle = defaultdict(dict)
        for s in selected:
            if (s['kind'] == 'capture' and s['atNs'] >= max(pressure_start, activation_upper)
                    and s['atNs']+s['durationNs'] < pressure_end):
                cycle = same_cycle[s['cycle']]
                if identity(s) in cycle: raise ValueError('Captura duplicada no ciclo')
                cycle[identity(s)] = s['durationNs']
        sums = [sum(c.values()) for c in same_cycle.values() if len(c) == 2]
        pooled[('/'.join(sorted(p['targetProfile'] for p in peers)), 'pressure_live' if adverse else 'steady', 'captureSum', 'same_process_cycles')].extend(sums)
        if quantile_gate(sums, 99, 2_000_000) is False: ep_failures.append('INDIVIDUAL_CAPTURE_SUM_FAILED')
        failures.extend(ep_failures);missing.extend(ep_missing)
        episodes.append(dict(episode=record['episode'], counts=counts, failures=ep_failures,
                             missing=ep_missing, peers=peers, debtStartNs=list(debts.values()),
                             pressureIntervalNs=[pressure_start, pressure_end],
                             activationSkewNs=max(p['activatedNs'] for p in peers)-min(p['activatedNs'] for p in peers)))
    if len(episodes) != config['episodesPlanned']:
        missing.append('SERIAL_EPISODES_INCOMPLETE')
    coverage = []
    for (profile, phase, metric, unit), values in pooled.items():
        gates = {str(q): quantile_gate(values, q, 500_000 if metric == 'capture' and q == 95 else
                                      1_000_000 if metric == 'capture' else 2_000_000) for q in ((99,) if metric == 'captureSum' else (95, 99))}
        ordered=sorted(values)
        percentiles={q:(ordered[(len(ordered)*int(q)+99)//100-1] if len(ordered)>=MINIMUM[int(q)] else None) for q in gates}
        coverage.append(dict(profile=profile, phase=phase, metric=metric, unit=unit, count=len(values), gates=gates,quantilesNs=percentiles))
        if any(v is False for v in gates.values()): failures.append('POOLED_METRIC_FAILED')
        if any(v is None for v in gates.values()): missing.append('INSUFFICIENT_COVERAGE')
    baselines = [r['data'] for r in rows if r['type'] == 'resourceBaseline']
    idle = [r['data'] for r in rows if r['type'] == 'quiescenceEnd']
    idle_start = [r for r in rows if r['type'] == 'quiescenceStart']
    idle_end = [r for r in rows if r['type'] == 'quiescenceEnd']
    if len(idle_start) != len(idle_end) or len(idle) != config['episodesPlanned']:
        missing.append('QUIESCENCE_INCOMPLETE')
    for begin, end in zip(idle_start, idle_end):
        if end['generatorBeforeNs'] < begin['generatorAfterNs']:
            missing.append('QUIESCENCE_ORDER_INVALID')
        if end['generatorBeforeNs']-begin['generatorAfterNs'] < 5_000_000_000:
            missing.append('QUIESCENCE_TOO_SHORT')
        for field in ('threadIdentities', 'socketIdentities'):
            if not baselines or field not in baselines[0] or field not in end['data']:
                missing.append('RESOURCE_IDENTITIES_UNKNOWN')
            elif end['data'][field] != baselines[0][field]:
                failures.append('RESOURCE_IDENTITY_LEAK')
        for field in ('players', 'peerSockets', 'reservedSockets', 'transportPairs', 'liveObservations',
                      'negotiations', 'backlogGlobalSequences', 'terminalDebt', 'sharedLedgerSlots', 'connections'):
            if end['data'].get(field) is None: missing.append('RESOURCE_COUNTER_UNKNOWN')
            elif end['data'][field] != 0: failures.append('RESOURCE_COUNTER_LEAK')
    if any(idle_start[i+1]['generatorBeforeNs'] <= idle_end[i]['generatorAfterNs']
           for i in range(min(len(idle_start),len(idle_end))-1)):
        missing.append('QUIESCENCE_ORDER_INVALID')
    # Gates ainda sem prova completa bloqueiam campanhas; nunca emitem aprovação parcial.
    missing.append('END_TO_END_COST_GATE')
    return dict(instrument=VERSION, config=config, episodes=episodes, coverage=coverage,
                clockOffsetEnvelopeNs=offset, clockProofs=clocks, globalGates=global_gates, failures=sorted(set(failures)),
                missing=sorted(set(missing)), status='FAILED' if failures else 'INCONCLUSIVE',
                authorizedAcceptance=False)
