"""Regressão das fronteiras de evidência da metodologia integrada."""
import unittest
from scale0054 import clock_interval, histogram_delta, quantile_gate, analyze, VERSION
from scale_methodology import boundary_edges


class Scale0054Test(unittest.TestCase):
    def episode_rows(self, duplicate_participant=False):
        """Dois peers completos com 60 capturas cada; pooling saudável daria falso p99."""
        authority='00000000-0000-0000-0000-000000000001'
        peers, samples = [], []
        for context in (1, 2):
            key=dict(authority=authority, context=context, generation=1,
                     participant=1 if duplicate_participant else context, destinationGeneration=1)
            peers.append(dict(identity=key, targetProfile='N', bootstrapNs=1, activatedNs=10_000_000_001,
                              warmupSnapshots=100, closedNs=16_000_000_001))
            for cycle in range(60):
                samples.append(dict(key, kind='capture', cycle=cycle, atNs=10_100_000_000+cycle*1000,
                                    durationNs=100, value=0, reason=''))
        clocks=[dict(type=t,generatorBeforeNs=0,generatorAfterNs=0,data=dict(serverNs=0))
                for t in ('clockBefore','clockAfter')]
        return [dict(type='config',data=dict(instrument=VERSION,episodesPlanned=1)),*clocks,
                dict(type='episode',data=dict(episode=1,peers=peers)),
                dict(type='observations',data=dict(version='scale-observation-v1',overflow=False,rows=samples))]

    def test_two_contexts_of_same_participant_cannot_form_c2(self):
        with self.assertRaises(ValueError): analyze(self.episode_rows(True))

    def test_healthy_samples_do_not_supply_each_others_p99_coverage(self):
        result=analyze(self.episode_rows())
        capture=[r for r in result['coverage'] if r['metric']=='capture']
        self.assertEqual([60,60], [r['count'] for r in capture])
        self.assertTrue(all(r['gates']['99'] is None for r in capture))
        self.assertIn('INSUFFICIENT_COVERAGE',result['missing'])

    def test_quiescent_end_without_start_does_not_prove_cleanup(self):
        rows=self.episode_rows()+[dict(type='quiescenceEnd',generatorBeforeNs=20_000_000_000,
                                     generatorAfterNs=20_000_000_001,data={})]
        self.assertIn('QUIESCENCE_INCOMPLETE',analyze(rows)['missing'])

    def test_clock_uses_roundtrip_interval_and_can_have_negative_offset(self):
        self.assertEqual((-8, -3), clock_interval(dict(generatorBeforeNs=10, generatorAfterNs=15, data=dict(serverNs=7))))

    def test_clock_rejects_reversed_monotonic_interval(self):
        with self.assertRaises(ValueError):
            clock_interval(dict(generatorBeforeNs=11, generatorAfterNs=10, data=dict(serverNs=7)))

    def test_sample_minimum_is_required_for_each_quantile(self):
        self.assertIsNone(quantile_gate([1]*19, 95, 1))
        self.assertTrue(quantile_gate([1]*20, 95, 1))
        self.assertIsNone(quantile_gate([1]*99, 99, 1))
        self.assertTrue(quantile_gate([1]*100, 99, 1))

    def test_absolute_inclusive_and_strict_thresholds(self):
        self.assertTrue(quantile_gate([500000]*100, 95, 500000))
        self.assertFalse(quantile_gate([500001]*100, 95, 500000))
        self.assertFalse(quantile_gate([33333000]*100, 99, 33333000, True))

    def test_old_histogram_cannot_be_mixed(self):
        old = dict(histogram=[0]*256)
        with self.assertRaises(ValueError): histogram_delta(old, old)

    def test_aligned_histogram_subtraction(self):
        base = dict(format='contract-boundary-v1', edges=boundary_edges(), histogram=[0]*253)
        end = dict(base, histogram=[1]*253)
        self.assertEqual([1]*253, histogram_delta(base, end))
        with self.assertRaises(ValueError): histogram_delta(end, base)

    def test_unknown_quiescence_and_missing_episode_never_pass(self):
        rows = [dict(type='config', data=dict(instrument=VERSION, episodesPlanned=3)),
                dict(type='observations', data=dict(version='scale-observation-v1', overflow=False, rows=[]))]
        result = analyze(rows)
        self.assertEqual('INCONCLUSIVE', result['status'])
        self.assertFalse(result['authorizedAcceptance'])
        self.assertIn('SERIAL_EPISODES_INCOMPLETE', result['missing'])
        self.assertIn('QUIESCENCE_INCOMPLETE', result['missing'])

    def test_observer_overflow_does_not_approve(self):
        rows = [dict(type='config', data=dict(instrument=VERSION, episodesPlanned=1)),
                dict(type='observations', data=dict(version='scale-observation-v1', overflow=True, rows=[]))]
        self.assertIn('OBSERVATION_MISSING_OR_OVERFLOW', analyze(rows)['missing'])


if __name__ == '__main__':
    unittest.main()
