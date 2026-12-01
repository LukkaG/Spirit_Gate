"""Casos determinísticos e propriedades geradas; nenhuma campanha ou novo aceite real."""
from dataclasses import replace
from fractions import Fraction
import random
import unittest

import scale_methodology as method
from scale_acceptance import bounds
from test_scale_acceptance import histogram as legacy_histogram

SECOND = 1_000_000_000
AUTHORITY = '00000000-0000-0000-0000-000000000001'


def peers(profile='NP'):
    first = method.Peer(method.Identity(AUTHORITY,1,1,1,1),profile[0],0)
    second = method.Peer(method.Identity(AUTHORITY,2,1,2,1),profile[1],1)
    return [replace(peer, activated_ns=10*SECOND, debt_started_ns=11*SECOND,
                    isolated_ns=16*SECOND, cause='DEADLINE')
            if peer.profile in ('P','R') else peer for peer in (first,second)]


def quiet():
    return dict(closedAtNs=70*SECOND,atNs=75*SECOND,jvmAlive=True,newThreads=[],newSockets=[],
                resources=dict.fromkeys(('players','peerSockets','reservedSockets','transportPairs','liveObservations',
                    'negotiations','backlogGlobalSequences','terminalDebt','sharedLedgerSlots','connections'),0))


def diagnose(group):
    return method.lifecycle(group,10*SECOND,10*SECOND,70*SECOND,
        continuity_proven=[p.identity for p in group if p.profile in ('N','L')],quiescence=quiet())


class LifecycleProposalTest(unittest.TestCase):
    def test_app9_deadline_cannot_be_applied_to_legacy_presentations(self):
        for application in (6,7,8):
            with self.assertRaises(ValueError):
                method.lifecycle(peers(),10*SECOND,10*SECOND,70*SECOND,application=application)

    def test_adverse_disconnected_before_collection_is_inconclusive(self):
        group = peers()
        group[1] = replace(group[1],activated_ns=0,debt_started_ns=SECOND,isolated_ns=6*SECOND,warmup_healthy=False)
        result = diagnose(group)
        self.assertEqual('INCONCLUSIVE',result['diagnosticStatus'])
        self.assertIn('ADVERSE_DISCONNECTED_BEFORE_COLLECTION',result['missing'])
        self.assertFalse(result['authorizedAcceptance'])

    def test_activation_inside_collection_and_expected_isolation_remain_proposal_only(self):
        for profile in ('NP','NR','PP'):
            with self.subTest(profile=profile):
                result = diagnose(peers(profile))
                self.assertEqual('ELIGIBLE_UNDER_PROPOSAL',result['diagnosticStatus'])
                self.assertFalse(result['authorizedAcceptance'])
        group = [replace(p,activated_ns=12*SECOND,debt_started_ns=13*SECOND,isolated_ns=18*SECOND)
                 if p.profile in ('P','R') else p for p in peers()]
        result = method.lifecycle(group,10*SECOND,12*SECOND,70*SECOND,
            continuity_proven=[group[0].identity],quiescence=quiet())
        self.assertEqual('ELIGIBLE_UNDER_PROPOSAL',result['diagnosticStatus'])

    def test_unexpected_healthy_loss_is_failure_even_with_deadline_reason(self):
        for profile in ('NP','NL','LL'):
            group = peers(profile)
            group[0] = replace(group[0],isolated_ns=20*SECOND,cause='DEADLINE')
            self.assertEqual('FAILED',diagnose(group)['diagnosticStatus'])

    def test_no_added_grace_or_extended_recovery_deadline(self):
        group = peers()
        group[1] = replace(group[1],isolated_ns=16*SECOND-1)
        self.assertEqual('FAILED',diagnose(group)['diagnosticStatus'])
        group[1] = replace(group[1],isolated_ns=16*SECOND+1)
        self.assertEqual('INCONCLUSIVE',diagnose(group)['diagnosticStatus'])
        group[1] = replace(group[1],isolated_ns=16*SECOND,cause='HISTORY')
        self.assertEqual('FAILED',diagnose(group)['diagnosticStatus'])

    def test_missing_healthy_progress_and_live_quiescence_do_not_pass(self):
        group = peers()
        result = method.lifecycle(group,10*SECOND,10*SECOND,70*SECOND)
        self.assertEqual('INCONCLUSIVE',result['diagnosticStatus'])
        self.assertIn('HEALTHY_CONTINUITY_NOT_PROVEN',result['missing'])
        self.assertIn('LIVE_QUIESCENCE_NOT_PROVEN',result['missing'])
        q = quiet()
        q['resources'] = {}
        self.assertEqual('INCONCLUSIVE',method.lifecycle(group,10*SECOND,10*SECOND,70*SECOND,
            continuity_proven=[group[0].identity],quiescence=q)['diagnosticStatus'])

    def test_isolation_after_end_and_hidden_resource_cannot_pass(self):
        group = peers()
        group[1] = replace(group[1],debt_started_ns=80*SECOND,isolated_ns=85*SECOND)
        self.assertEqual('INCONCLUSIVE',diagnose(group)['diagnosticStatus'])
        group = peers()
        q = quiet()
        q['resources']['extraContext'] = 1
        self.assertEqual('FAILED',method.lifecycle(group,10*SECOND,10*SECOND,70*SECOND,
            continuity_proven=[group[0].identity],quiescence=q)['diagnosticStatus'])

    def test_foreign_owner_authority_cannot_supply_a_second_peer(self):
        group = peers()
        group[1] = replace(group[1],identity=replace(group[1].identity,authority='00000000-0000-0000-0000-000000000002'))
        with self.assertRaises(ValueError):diagnose(group)

    def test_unmeasured_quiescent_identities_and_boolean_clock_do_not_pass(self):
        group = peers()
        for key in ('newThreads','newSockets','atNs'):
            for value in (None,False,0):
                q = quiet()
                q[key] = value
                self.assertEqual('INCONCLUSIVE',method.lifecycle(group,10*SECOND,10*SECOND,70*SECOND,
                    continuity_proven=[group[0].identity],quiescence=q)['diagnosticStatus'])


class ProfileCoverageTest(unittest.TestCase):
    def samples(self, group, cycles=100):
        return [method.Sample(p.identity,p.profile,'pressure_live','capture',11*SECOND+i*33_333_333,i,100_000)
                for i in range(cycles) for p in group]

    def test_inverted_seats_preserve_effective_identity_and_profile(self):
        group = peers()
        before, sums_before = method.phase_samples(group,self.samples(group),'pressure_live',10*SECOND,16*SECOND)
        swapped = [replace(p,seat=1-p.seat) for p in group]
        after, sums_after = method.phase_samples(swapped,self.samples(swapped),'pressure_live',10*SECOND,16*SECOND)
        self.assertEqual(before,after)
        self.assertEqual(sums_before,sums_after)
        self.assertEqual(100,len(before[(group[1].identity,'P','pressure_live','capture')]))

    def test_healthy_warmup_of_p_cohort_cannot_be_labeled_as_pressure_of_p(self):
        group = peers()
        sample = method.Sample(group[1].identity,'N','warmup_healthy','capture',9*SECOND,1,1)
        data,_ = method.phase_samples(group,[sample],'warmup_healthy',0,10*SECOND)
        self.assertEqual([1],data[(group[1].identity,'N','warmup_healthy','capture')])
        with self.assertRaises(ValueError):
            method.phase_samples(group,[replace(sample,profile='P')],'warmup_healthy',0,10*SECOND)
        with self.assertRaises(ValueError):
            method.phase_samples(group,[replace(sample,phase='pressure_live',at_ns=11*SECOND)],
                'pressure_live',11*SECOND,16*SECOND)

    def test_reconnect_unknown_context_or_mislabeled_healthy_peer_is_rejected(self):
        group = peers()
        sample = self.samples(group,1)[1]
        for invalid in (replace(sample,identity=replace(sample.identity,context=3)),
                        replace(sample,identity=group[0].identity,profile='P')):
            with self.assertRaises(ValueError):
                method.phase_samples(group,[invalid],'pressure_live',10*SECOND,16*SECOND)

    def test_two_contexts_of_same_participant_cannot_form_c2_or_capture_sum(self):
        group = peers()
        group[1] = replace(group[1],identity=replace(group[1].identity,participant=group[0].identity.participant))
        with self.assertRaises(ValueError):diagnose(group)
        with self.assertRaises(ValueError):
            method.phase_samples(group,self.samples(group,1),'pressure_live',10*SECOND,16*SECOND)

    def test_sum_requires_same_owner_cycle_with_both_live_peers(self):
        group = peers()
        samples = self.samples(group,1)
        samples[1] = replace(samples[1],cycle=1)
        _, sums = method.phase_samples(group,samples,'pressure_live',10*SECOND,16*SECOND)
        self.assertEqual([],sums)
        late = replace(samples[0],at_ns=16*SECOND,phase='pressure_live')
        with self.assertRaises(ValueError):
            method.phase_samples(group,[late],'pressure_live',10*SECOND,70*SECOND)
        before_debt = replace(samples[0],at_ns=10*SECOND)
        with self.assertRaises(ValueError):
            method.phase_samples(group,[before_debt],'pressure_live',10*SECOND,16*SECOND)

    def test_unknown_phase_or_non_integer_clock_cannot_define_coverage(self):
        group = peers()
        for phase,start in (('unknown',10*SECOND),('pressure_live',True),('pressure_live',10.0*SECOND)):
            with self.assertRaises(ValueError):
                method.phase_samples(group,self.samples(group,1),phase,start,16*SECOND)

    def test_coverage_boundaries_and_empty_values(self):
        for q,n in ((.95,20),(.99,100)):
            self.assertEqual('INCONCLUSIVE',method.empirical_quantile([1]*(n-1),q)['diagnosticStatus'])
            self.assertEqual('ELIGIBLE_UNDER_PROPOSAL',method.empirical_quantile([1]*n,q)['diagnosticStatus'])
            self.assertIsNone(method.empirical_quantile([],q)['valueNs'])
        self.assertEqual('INCONCLUSIVE',method.empirical_quantile([1]*50,.99)['diagnosticStatus'])
        self.assertEqual('INCONCLUSIVE',method.empirical_quantile([1]*75,.99)['diagnosticStatus'])

    def test_codec_batches_in_same_cycle_are_not_duplicate_capture_samples(self):
        group = peers()
        sample = method.Sample(group[0].identity,'N','pressure_live','codec',11*SECOND,1,1,batch=1)
        grouped,_ = method.phase_samples(group,[sample,replace(sample,batch=2)],'pressure_live',10*SECOND,16*SECOND)
        self.assertEqual(2,len(grouped[(group[0].identity,'N','pressure_live','codec')]))
        with self.assertRaises(ValueError):
            method.phase_samples(group,[sample,sample],'pressure_live',10*SECOND,16*SECOND)

    def test_pooled_good_replica_cannot_hide_failed_or_insufficient_replica(self):
        good = method.proposal_result('ELIGIBLE_UNDER_PROPOSAL')
        def replica(row,index):
            return dict(row,replicaId=f'run-{index}',processIdentity=f'jvm-{index}',
                        signature=('app9','N/P',30,'pressure_live','DRAFT'))
        for state in ('FAILED','INCONCLUSIVE'):
            actual = method.replica_diagnostics([replica(good,1),replica(method.proposal_result(state),2),replica(good,3)])
            self.assertEqual(state,actual['diagnosticStatus'])
            self.assertFalse(actual['authorizedAcceptance'])
        self.assertFalse(method.replica_diagnostics([replica(good,i) for i in (1,2,3)])['authorizedAcceptance'])
        repeated = [replica(good,i) for i in (1,2,3)]
        repeated[1]['processIdentity'] = repeated[0]['processIdentity']
        with self.assertRaises(ValueError):method.replica_diagnostics(repeated)
        repeated[1]['processIdentity'] = 'other-jvm'
        repeated[1]['signature'] = ('app9','N/P',30,'warmup_healthy','DRAFT')
        with self.assertRaises(ValueError):method.replica_diagnostics(repeated)


class HistogramResolutionTest(unittest.TestCase):
    def test_original_bucket_crosses_contract_limit_and_cannot_be_reinterpreted_as_pass(self):
        original = bounds(legacy_histogram([(500_000,100)]),.95)
        self.assertEqual((458752,524288),original)
        self.assertEqual('INCONCLUSIVE',method.interval_gate(*original,500_000))

    def test_inclusive_and_strict_limits_have_distinct_exact_boundaries(self):
        self.assertEqual('PROVEN_WITHIN_INTERVAL',method.interval_gate(500000,500001,500000))
        self.assertEqual('PROVEN_OUTSIDE_INTERVAL',method.interval_gate(500001,500002,500000))
        self.assertEqual('PROVEN_OUTSIDE_INTERVAL',method.interval_gate(500000,500001,500000,strict=True))
        self.assertEqual('PROVEN_WITHIN_INTERVAL',method.interval_gate(499999,500000,500000,strict=True))

    def test_generated_boundary_intervals_contain_the_exact_order_statistic(self):
        rng = random.Random(53003)
        boundary = [value for limit in method.CONTRACT_LIMITS for value in (limit-1,limit,limit+1)]
        for case in range(240):
            values = boundary + [rng.randrange(0,40_000_000) for _ in range(rng.randrange(1,150))]
            for q in (.95,.99):
                hist = method.boundary_histogram(values)
                self.assertEqual(len(values),sum(hist['histogram']))
                lower,upper = method.boundary_quantile(hist,q)
                fraction = Fraction(str(q))
                rank = (fraction.numerator*len(values)+fraction.denominator-1)//fraction.denominator
                exact = sorted(values)[rank-1]
                self.assertLessEqual(lower,exact)
                self.assertLess(exact,upper)
                for limit in method.CONTRACT_LIMITS:
                    strict = limit == method.CONTRACT_LIMITS[-1]
                    decision = method.interval_gate(lower,upper,limit,strict)
                    self.assertEqual('PROVEN_WITHIN_INTERVAL' if (exact<limit if strict else exact<=limit)
                                     else 'PROVEN_OUTSIDE_INTERVAL',decision)

    def test_histogram_preserves_zero_maximum_and_rejects_incompatible_or_invalid_input(self):
        hist = method.boundary_histogram([0,2**63-1])
        self.assertEqual(2,hist['count'])
        self.assertIsNone(method.boundary_quantile(method.boundary_histogram([]),.99))
        for value in (-1,2**63,True,0.5):
            with self.assertRaises(ValueError):method.boundary_histogram([value])
        one = method.boundary_histogram([1])
        one['count'] = True
        with self.assertRaises(ValueError):method.boundary_quantile(one,.99)
        hist['edges'] = hist['edges'][:-1]
        with self.assertRaises(ValueError):method.boundary_quantile(hist,.99)


if __name__ == '__main__':
    unittest.main()
