"""Modelo diagnóstico da proposta005.3; não conectado ao aceite dos runners005.2."""
from bisect import bisect_right
from dataclasses import dataclass
from fractions import Fraction
from uuid import UUID

RECOVERY_NS = 5_000_000_000
CONTRACT_LIMITS = (500_000, 1_000_000, 2_000_000, 3_330_000, 33_333_000)
MINIMUM_SAMPLES_PROPOSED = {Fraction(95, 100): 20, Fraction(99, 100): 100}
PHASES = ('warmup_healthy','steady','pressure_live','post_loss','continuity')


@dataclass(frozen=True)
class Identity:
    """Chave efetiva do stream e destino; assento não faz parte da identidade."""
    authority: str
    context: int
    stream_generation: int
    participant: int
    destination_generation: int

    def __post_init__(self):
        object.__setattr__(self, 'authority', str(UUID(self.authority)))
        if any(type(value) is not int or value < 1 for value in (
                self.context, self.stream_generation, self.participant, self.destination_generation)):
            raise ValueError('Identidade efetiva inválida')


@dataclass(frozen=True)
class Peer:
    identity: Identity
    profile: str
    seat: int
    warmup_healthy: bool = True
    activated_ns: int | None = None
    debt_started_ns: int | None = None
    isolated_ns: int | None = None
    cause: str | None = None

    def __post_init__(self):
        if self.profile not in ('N', 'L', 'P', 'R') or self.seat not in (0, 1):
            raise ValueError('Perfil/assento inválido')
        if any(value is not None and (type(value) is not int or value < 0)
               for value in (self.activated_ns, self.debt_started_ns, self.isolated_ns)):
            raise ValueError('Timestamp inválido')


@dataclass(frozen=True)
class Sample:
    """Perfil efetivo da fase; no aquecimento saudável ele é N, mesmo na coorte P/R."""
    identity: Identity
    profile: str
    phase: str
    metric: str
    at_ns: int
    cycle: int
    value_ns: int
    batch: int | None = None


def proposal_result(status, **details):
    """Mesmo um resultado favorável do modelo nunca constitui aceite autorizado."""
    return dict(diagnosticStatus=status, authorizedAcceptance=False,
                requiresHumanApproval=True, **details)


def lifecycle(peers, collection_start_ns, activation_barrier_ns, collection_end_ns,
              continuity_proven=(), quiescence=None, application=9):
    """Classifica uma linha do tempo sintética em um único domínio monotônico normalizado."""
    if application != 9:
        raise ValueError('Modelo de isolamento é exclusivo do app9; não impõe seu DEADLINE ao legado')
    if (any(type(v) is not int for v in (collection_start_ns,activation_barrier_ns,collection_end_ns))
            or len(peers) != 2 or len({p.identity for p in peers}) != 2
            or len({p.identity.authority for p in peers}) != 1
            or len({p.identity.participant for p in peers}) != 2
            or len({(p.identity.context,p.identity.stream_generation) for p in peers}) != 2
            or len({p.seat for p in peers}) != 2
            or not 0 <= collection_start_ns <= activation_barrier_ns < collection_end_ns):
        raise ValueError('C2, identidades ou janela inválidos')
    failed, missing, isolation = [], [], []
    adverse = [p for p in peers if p.profile in ('P', 'R')]
    for peer in peers:
        if peer.warmup_healthy is not True:
            missing.append('HEALTHY_WARMUP_NOT_PROVEN')
        if peer.profile in ('N', 'L'):
            if peer.isolated_ns is not None:
                failed.append('UNEXPECTED_HEALTHY_LOSS')
            if adverse and peer.identity not in continuity_proven:
                missing.append('HEALTHY_CONTINUITY_NOT_PROVEN')
            continue
        if peer.isolated_ns is not None and peer.isolated_ns < collection_start_ns:
            missing.append('ADVERSE_DISCONNECTED_BEFORE_COLLECTION')
        if not peer.warmup_healthy or peer.activated_ns != activation_barrier_ns:
            missing.append('HEALTHY_WARMUP_OR_ACTIVATION_BARRIER_NOT_PROVEN')
        if peer.debt_started_ns is None or peer.isolated_ns is None:
            missing.append('ISOLATION_OR_DEBT_NOT_OBSERVED')
            continue
        if peer.debt_started_ns >= collection_end_ns or peer.isolated_ns > collection_end_ns:
            missing.append('ISOLATION_OUTSIDE_COLLECTION')
        expiry = peer.debt_started_ns + RECOVERY_NS
        isolation.append({'identity': peer.identity, 'expiryNs': expiry,
                          'observedNs': peer.isolated_ns, 'latenessNs': peer.isolated_ns - expiry})
        if peer.cause != 'DEADLINE' or peer.isolated_ns < expiry:
            failed.append('UNEXPECTED_ISOLATION')
        elif peer.isolated_ns > expiry:
            # Não acrescentar tolerância ao prazo: a resolução temporal requer decisão própria.
            missing.append('ISOLATION_TIMELINESS_UNRESOLVED')
        if peer.debt_started_ns < activation_barrier_ns:
            missing.append('DEBT_STARTED_BEFORE_ADVERSE_ACTIVATION')
    if quiescence is None:
        missing.append('LIVE_QUIESCENCE_NOT_PROVEN')
    elif not isinstance(quiescence,dict):
        missing.append('LIVE_QUIESCENCE_NOT_PROVEN')
    else:
        valid_times = all(type(quiescence.get(key)) is int and quiescence[key]>=0
                          for key in ('atNs','closedAtNs'))
        if (not valid_times or quiescence.get('jvmAlive') is not True
                or (valid_times and (quiescence['atNs'] - quiescence['closedAtNs'] < RECOVERY_NS
                    or quiescence['closedAtNs'] < collection_end_ns))):
            missing.append('LIVE_QUIESCENCE_NOT_PROVEN')
        if valid_times and any(peer.isolated_ns is not None and peer.isolated_ns > quiescence['closedAtNs'] for peer in peers):
            missing.append('ISOLATION_AFTER_REPORTED_CLOSE')
        required = ('players','peerSockets','reservedSockets','transportPairs','liveObservations',
                    'negotiations','backlogGlobalSequences','terminalDebt','sharedLedgerSlots','connections')
        if not isinstance(quiescence.get('resources'),dict):
            missing.append('QUIESCENT_COUNTERS_INCOMPLETE')
        elif any(k not in quiescence['resources'] or type(quiescence['resources'][k]) is not int
               or quiescence['resources'][k] < 0 for k in required):
            missing.append('QUIESCENT_COUNTERS_INCOMPLETE')
        elif any(type(value) is not int or value < 0 for value in quiescence['resources'].values()):
            missing.append('QUIESCENT_COUNTERS_INVALID')
        elif any(quiescence['resources'].values()):
            failed.append('RESOURCES_NOT_RETURNED')
        for key in ('newThreads','newSockets'):
            evidence = quiescence.get(key)
            if (not isinstance(evidence,list) or any(
                    not ((type(item) is int and item>=0) or (isinstance(item,str) and item)) for item in evidence)):
                missing.append('QUIESCENT_IDENTITIES_NOT_MEASURED')
            elif evidence:
                failed.append('RESOURCES_NOT_RETURNED')
    status = 'FAILED' if failed else 'INCONCLUSIVE' if missing else 'ELIGIBLE_UNDER_PROPOSAL'
    return proposal_result(status, scope='lifecycle', failures=sorted(set(failed)), missing=sorted(set(missing)), isolation=isolation)


def phase_samples(peers, samples, phase, start_ns, end_ns):
    """Não mistura perfis, identidades/contextos ou amostras posteriores à perda."""
    if (phase not in PHASES or any(type(value) is not int for value in (start_ns,end_ns))
            or len(peers) != 2 or len({p.identity for p in peers}) != 2
            or len({p.identity.authority for p in peers}) != 1
            or len({p.identity.participant for p in peers}) != 2
            or len({(p.identity.context,p.identity.stream_generation) for p in peers}) != 2
            or not 0 <= start_ns < end_ns):
        raise ValueError('Peers/janela inválidos')
    known = {peer.identity: peer for peer in peers}
    grouped = {}
    cycles = {}
    seen = set()
    for sample in samples:
        if (sample.identity not in known
                or sample.phase not in PHASES
                or type(sample.value_ns) is not int or not 0 <= sample.value_ns < 2**63
                or type(sample.at_ns) is not int or type(sample.cycle) is not int or sample.cycle < 0
                or sample.metric not in ('capture','codec')
                or (sample.metric == 'codec' and (type(sample.batch) is not int or sample.batch < 0))):
            raise ValueError('Amostra sem identidade, perfil ou valor verificável')
        if sample.phase != phase:
            continue
        peer = known[sample.identity]
        effective_profile = 'N' if phase == 'warmup_healthy' else peer.profile
        if sample.profile != effective_profile:
            raise ValueError('Perfil efetivo da fase diverge do perfil registrado')
        if not start_ns <= sample.at_ns < end_ns or (peer.isolated_ns is not None and sample.at_ns >= peer.isolated_ns):
            raise ValueError('Amostra fora da fase ativa')
        if phase == 'pressure_live' and any(p.profile in ('P','R') and (
                p.activated_ns is None or sample.at_ns < p.activated_ns
                or p.debt_started_ns is None or sample.at_ns < p.debt_started_ns
                or (p.isolated_ns is not None and sample.at_ns >= p.isolated_ns)) for p in peers):
            raise ValueError('Pressão viva exige ambos os participantes ativos após a barreira')
        key = (sample.identity, sample.metric, sample.cycle if sample.metric == 'capture' else sample.batch)
        if key in seen:
            raise ValueError('Amostra duplicada do mesmo ciclo')
        seen.add(key)
        grouped.setdefault((sample.identity, sample.profile, phase, sample.metric), []).append(sample.value_ns)
        if sample.metric == 'capture':
            cycles.setdefault(sample.cycle, {})[sample.identity] = sample
    simultaneous = []
    for entries in cycles.values():
        if len(entries) == 2:
            # O ciclo é do mesmo owner/domínio de relógio; não somar amostras de ciclos diferentes.
            simultaneous.append(sum(item.value_ns for item in entries.values()))
    return grouped, simultaneous


def empirical_quantile(values, quantile):
    q = Fraction(str(quantile))
    if q not in MINIMUM_SAMPLES_PROPOSED:
        raise ValueError('Quantil sem proposta de cobertura')
    if any(type(value) is not int or not 0 <= value < 2**63 for value in values):
        raise ValueError('Amostra inválida')
    if len(values) < MINIMUM_SAMPLES_PROPOSED[q]:
        return proposal_result('INCONCLUSIVE', count=len(values), valueNs=None)
    rank = (q.numerator * len(values) + q.denominator - 1) // q.denominator
    return proposal_result('ELIGIBLE_UNDER_PROPOSAL', count=len(values), valueNs=sorted(values)[rank - 1])


def interval_gate(lower, upper_exclusive, limit, strict=False):
    """Classificação diagnóstica de intervalo inteiro; não arredonda para obter aprovação."""
    if any(type(value) is not int for value in (lower, upper_exclusive, limit)) or not 0 <= lower < upper_exclusive:
        raise ValueError('Intervalo inválido')
    if (upper_exclusive <= limit if strict else upper_exclusive - 1 <= limit):
        return 'PROVEN_WITHIN_INTERVAL'
    if (lower >= limit if strict else lower > limit):
        return 'PROVEN_OUTSIDE_INTERVAL'
    return 'INCONCLUSIVE'


def boundary_edges():
    """Formato experimental separado: mesmas faixas gerais e cortes exatos nos limites."""
    edges = {0, 1, 2, 3, 2**63}
    edges.update(2**e + s * 2**(e-2) for e in range(2,63) for s in range(4))
    edges.update(limit + 1 for limit in CONTRACT_LIMITS[:-1])  # Limites inclusivos ≤L.
    edges.add(CONTRACT_LIMITS[-1])  # Owner estrito <L.
    return tuple(sorted(edges))


def boundary_histogram(values):
    edges = boundary_edges()
    bins = [0] * (len(edges) - 1)
    for value in values:
        if type(value) is not int or not 0 <= value < 2**63:
            raise ValueError('Duração inválida')
        bins[bisect_right(edges,value)-1] += 1
    return {'format':'contract-boundary-v1-DRAFT','edges':edges,'histogram':bins,'count':sum(bins)}


def boundary_quantile(histogram, quantile):
    edges, bins = histogram['edges'], histogram['histogram']
    q = Fraction(str(quantile))
    if (histogram['format'] != 'contract-boundary-v1-DRAFT' or tuple(edges) != boundary_edges()
            or not isinstance(bins,list) or any(type(edge) is not int for edge in edges)
            or type(histogram.get('count')) is not int or histogram['count'] < 0
            or len(bins) != len(edges)-1 or any(type(n) is not int or n < 0 for n in bins)
            or sum(bins) != histogram['count'] or not 0 < q <= 1):
        raise ValueError('Histograma experimental incompatível')
    if not histogram['count']:
        return None
    rank = (q.numerator * histogram['count'] + q.denominator-1)//q.denominator
    for i,count in enumerate(bins):
        rank -= count
        if rank <= 0:return edges[i], edges[i+1]
    raise ValueError('Quantil não encontrado')


def replica_diagnostics(results):
    """Réplicas independentes continuam obrigatórias; episódios não as substituem."""
    if len(results) != 3:
        raise ValueError('São necessárias três réplicas independentes')
    if (any(not isinstance(row.get('signature'),(tuple,list)) or not row['signature']
            or not isinstance(row.get('replicaId'),str) or not row['replicaId']
            or not isinstance(row.get('processIdentity'),str) or not row['processIdentity'] for row in results)
            or len({row['replicaId'] for row in results}) != 3
            or len({row['processIdentity'] for row in results}) != 3
            or any(tuple(row['signature']) != tuple(results[0]['signature']) for row in results)):
        raise ValueError('Episódios no mesmo processo ou assinaturas incompatíveis não são réplicas independentes')
    states = [row['diagnosticStatus'] for row in results]
    if any(state not in ('FAILED','INCONCLUSIVE','ELIGIBLE_UNDER_PROPOSAL') for state in states):
        raise ValueError('Estado desconhecido')
    state = 'FAILED' if 'FAILED' in states else 'INCONCLUSIVE' if 'INCONCLUSIVE' in states else 'ELIGIBLE_UNDER_PROPOSAL'
    return proposal_result(state, individual=states)
