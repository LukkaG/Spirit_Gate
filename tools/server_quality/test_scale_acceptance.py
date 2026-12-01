"""Testa recusas e agregação dos oráculos sem executar campanhas ou aprovar desempenho."""
import copy
import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import scale_acceptance as gates
import run_scale005_2 as runner
import run_presentation_calibration as calibration


def histogram(values):
    bins = [0] * 256
    for value, count in values:
        exponent = max(1, value).bit_length() - 1
        subdivision = (value >> max(0, exponent - 2)) & 3
        bins[4 * exponent + subdivision] += count
    return {'histogram': bins, 'count': sum(bins)}


def sample():
    timers = {name: histogram([(100_000, 100)]) for name in gates.TIMERS}
    window = {name: gates.quantiles(value) for name, value in timers.items()}
    window['lagStreaksOverTickDelta'] = 0
    return {'config': dict(players=2, seed=42, warmup=10, seconds=60, hz=10, actions=5,
                           behavior='BOW', profiles=['N','N'], delay=100, cycles=1),
            'histograms': [timers], 'windows': [window]}


class HistogramGateTest(unittest.TestCase):
    def test_adds_bucket_frequencies_before_quantiles(self):
        samples = [sample() for _ in range(3)]
        samples[0]['histograms'][0]['owner'] = histogram([(4_000_000, 2)])
        samples[1]['histograms'][0]['owner'] = histogram([(10_000, 100)])
        samples[2]['histograms'][0]['owner'] = histogram([(10_000, 100)])
        for item in samples:
            item['windows'][0]['owner'] = gates.quantiles(item['histograms'][0]['owner'])
        actual = gates.aggregate(samples)
        self.assertEqual(202, actual['histograms']['owner']['count'])
        self.assertEqual(gates.bounds(histogram([(4_000_000,2),(10_000,200)]), .99)[1],
                         actual['window']['owner']['p99Ns'])
        self.assertTrue(actual['accepted'])

    def test_aggregate_cannot_hide_failed_individual_run(self):
        samples = [sample() for _ in range(3)]
        bad = histogram([(100_000,98),(1_200_000,2)])
        samples[0]['histograms'][0]['captureSeat0'] = bad
        samples[0]['windows'][0]['captureSeat0'] = gates.quantiles(bad)
        actual = gates.aggregate(samples)
        self.assertTrue(gates.accepted(actual['aggregateGates']))
        self.assertFalse(actual['individualGates'][0]['capture'])
        self.assertFalse(actual['accepted'])

    def test_missing_metric_and_empty_histogram_never_pass(self):
        actual = sample()['windows'][0]
        actual.pop('codecSeat1')
        self.assertIsNone(gates.absolute(actual)['codec'])
        self.assertFalse(gates.accepted(gates.absolute(actual)))
        self.assertEqual((None,None), gates.bounds(histogram([]), .99))
        actual['owner'] = gates.quantiles(histogram([]))
        self.assertIsNone(gates.absolute(actual)['owner'])

    def test_rejects_malformed_negative_regressed_and_incoherent_histograms(self):
        good = histogram([(100,1)])
        for malformed in ({'histogram': [], 'count':0},
                          {'histogram': [-1]+[0]*255, 'count':-1},
                          {'histogram': [0]*256, 'count':1},
                          {'histogram': [False]*256, 'count':0}):
            with self.subTest(malformed=malformed['count']), self.assertRaises(ValueError):
                gates.histogram_delta(histogram([]), malformed)
        with self.assertRaises(ValueError):
            gates.histogram_delta(good, histogram([]))

    def test_rejects_incompatible_cells_or_missing_repetitions(self):
        with self.assertRaises(ValueError):
            gates.aggregate([sample()]*2)
        incompatible = [sample() for _ in range(3)]
        incompatible[-1]['config']['hz'] = 30
        with self.assertRaises(ValueError):
            gates.aggregate(incompatible)
        absent = [sample() for _ in range(3)]
        absent[-1]['histograms'][0].pop('captureSeat1')
        with self.assertRaises(ValueError):
            gates.aggregate(absent)

    def test_concurrent_snapshot_count_skew_is_preserved_without_inventing_buckets(self):
        start, end = histogram([(100,5)]), histogram([(100,15)])
        start['count'] = 6
        end['count'] = 17
        result = gates.histogram_delta(start,end,concurrent_snapshots=True)
        self.assertEqual(10,result['count'])
        self.assertEqual(11,result['exportedCountDelta'])
        self.assertEqual([1,2],result['snapshotCountSkew'])
        with self.assertRaises(ValueError):gates.histogram_delta(start,end)

    def test_soak_gate_rejects_duplicated_cells_even_with_accepted_true(self):
        diagnostic = {'state':'ABSOLUTE_DIAGNOSTICS_PASS',
                      'cells':[{'hz':10,'profile':'N/N','accepted':True}]*18}
        with self.assertRaises(ValueError):gates.validate_diagnostic_evidence(diagnostic)

    def test_soak_gate_recomputes_histograms_instead_of_trusting_accepted_flag(self):
        cells = []
        for hz in (10,15,30):
            for profile in ('N/N','N/L','N/P','L/L','P/P','N/R'):
                series = [sample() for _ in range(3)]
                for item in series:item['config'].update(hz=hz,profiles=profile.split('/'))
                cells.append({'hz':hz,'profile':profile,'accepted':True,
                              'individual':[{'candidateAbsolute':gates.absolute(s['windows'][0])} for s in series],
                              'series':{'cand':series},'aggregate':{'cand':gates.aggregate(series)}})
        diagnostic = {'state':'ABSOLUTE_DIAGNOSTICS_PASS','cells':cells}
        self.assertTrue(gates.validate_diagnostic_evidence(diagnostic))
        diagnostic['cells'][0]['series']['cand'][0]['windows'][0]['owner']['p99Ns'] = 40_000_000
        with self.assertRaises(ValueError):gates.validate_diagnostic_evidence(diagnostic)

    def test_failed_and_inconclusive_comparisons_are_not_success(self):
        self.assertFalse(gates.accepted({'owner':False}))
        self.assertFalse(gates.accepted({'owner':None}))
        self.assertFalse(gates.accepted({}))
        self.assertFalse(gates.absolute({'owner':{'p99Ns':33_333_000}})['owner'])


class ProvenanceTest(unittest.TestCase):
    def test_single_b15_process_requires_real_harness_and_server_origins(self):
        with tempfile.TemporaryDirectory(dir=gates.ROOT / '.task-checkpoints') as temporary:
            root = Path(temporary)
            folder = root/'classes'
            expected = {}
            required = ('com.projetok.multiplayer.PresentationCalibration',
                        'com.projetok.multiplayer.LocalSimulationServer')
            lines = []
            for name in required:
                target = folder/(name.replace('.','/')+'.class')
                target.parent.mkdir(parents=True,exist_ok=True)
                target.write_bytes(b'bytecode')
                expected[target.relative_to(folder).as_posix()] = gates.sha256(target)
                lines.append(f'[0ms][info][class,load] {name} source: {folder.as_uri()}/')
            log = root/'b15-classes-7.log'
            log.write_text('\n'.join(lines))
            self.assertEqual(1,len(gates.loaded_provenance([log],str(folder),{str(folder):expected},required_main=required)))
            log.write_text(lines[0])
            with self.assertRaises(ValueError):
                gates.loaded_provenance([log],str(folder),{str(folder):expected},required_main=required)

    def test_rejects_missing_empty_modified_and_unapproved_reference(self):
        with tempfile.TemporaryDirectory(dir=gates.ROOT / '.task-checkpoints') as temporary:
            root = Path(temporary)
            folder = root/'ref'
            folder.mkdir()
            path = root/'approval.json'
            entry = {'path':'ref','sha256':{'com/projetok/multiplayer/ScaleTcpServer.class':'missing'}}
            manifest = {'humanApproved':True,'baseline':'SCALE-005.2-LOCAL/60312c0c',
                        'roots':{'reference':entry}}
            path.write_text(json.dumps(manifest))
            with patch.object(gates,'ROOT',root):
                with self.assertRaises(FileNotFoundError):
                    gates.verified_roots(path,None,root/'absent')
                with self.assertRaises(ValueError):
                    gates.verified_roots(path,None,folder)
                target = folder/'com/projetok/multiplayer/ScaleTcpServer.class'
                target.parent.mkdir(parents=True)
                target.write_bytes(b'\xca\xfe\xba\xbe\x00\x00\x00=')
                entry['sha256'][target.relative_to(folder).as_posix()] = gates.sha256(target)
                path.write_text(json.dumps(manifest))
                gates.verified_roots(path,None,folder)
                target.write_bytes(target.read_bytes()+b'changed')
                with self.assertRaises(ValueError):
                    gates.verified_roots(path,None,folder)
                manifest['humanApproved'] = False
                path.write_text(json.dumps(manifest))
                with self.assertRaises(ValueError):
                    gates.verified_roots(path,None,folder)

    def test_actual_loaded_source_cannot_fall_back_to_candidate(self):
        with tempfile.TemporaryDirectory(dir=gates.ROOT / '.task-checkpoints') as temporary:
            root = Path(temporary)
            ref, cand = root/'ref', root/'cand'
            relative = 'com/projetok/multiplayer/ScaleTcpServer.class'
            for folder in (ref,cand):
                (folder/relative).parent.mkdir(parents=True)
                (folder/relative).write_bytes(b'bytecode')
            logs = []
            for pid, main in ((7,'ScaleTcpServer'),(8,'ScalePlayerSimulator')):
                log = root/f'classes-{pid}.log'
                log.write_text(f'[0ms][info][class,load] com.projetok.multiplayer.{main} source: {cand.as_uri()}/\n')
                logs.append(log)
            expected = {str(ref):{relative:gates.sha256(ref/relative)}}
            with self.assertRaisesRegex(ValueError,'Origem carregada divergente'):
                gates.loaded_provenance(logs,str(ref),expected,7)


class DiagnosticExitTest(unittest.TestCase):
    def test_failed_comparison_exits_two_and_preserves_three_runs_and_aggregate(self):
        with tempfile.TemporaryDirectory(dir=gates.ROOT / '.task-checkpoints') as temporary:
            root = Path(temporary)
            candidate, reference, driver = (root/name for name in ('cand','ref','driver'))
            for folder in (candidate,reference,driver):
                folder.mkdir()
            approval = root/'approval.json'
            approval.write_text('{}')
            actual = sample()
            actual['windows'][0]['owner']['p99Ns'] = 40_000_000
            actual['histograms'][0]['owner'] = histogram([(40_000_000,100)])
            actual['windows'][0]['owner'] = gates.quantiles(actual['histograms'][0]['owner'])
            args = ['runner','diagnostic','--candidate',str(candidate),'--reference',str(reference),
                    '--driver',str(driver),'--provenance-manifest',str(approval),'--output',str(root/'out')]
            with patch('sys.argv',args), patch.object(runner.sys,'platform','linux'), \
                 patch.object(runner.subprocess,'check_output',return_value='openjdk version "17.0.21"'), \
                 patch.object(runner,'verified_roots',return_value=({},{})), \
                 patch.object(runner,'command',side_effect=lambda *a:copy.deepcopy(actual)) as execute:
                with self.assertRaises(SystemExit) as error:
                    runner.main()
            self.assertEqual(2,error.exception.code)
            self.assertEqual(6,execute.call_count)
            state = json.loads((root/'out/diagnostic-summary.json').read_text())
            self.assertEqual('GATE_NOT_MET',state['state'])
            self.assertEqual(3,len(state['cells'][0]['individual']))
            self.assertFalse(state['cells'][0]['aggregate']['cand']['accepted'])
            self.assertNotIn(str(candidate),execute.call_args_list[0].args[1].split(os.pathsep))


class ResourceAssemblyTest(unittest.TestCase):
    def test_shared_copy_rejects_extra_missing_or_modified_resource(self):
        with tempfile.TemporaryDirectory(dir=gates.ROOT / '.task-checkpoints') as temporary:
            root = Path(temporary)
            before = root/'before'
            before.mkdir()
            resource = root/'.task-checkpoints/common'
            resource.mkdir(parents=True)
            data = resource/'existing.png'
            data.write_bytes(b'original')
            expected = {'server/src/main/resources/existing.png':gates.sha256(data)}
            (before/'sha256.json').write_text(json.dumps(expected))
            with patch.object(calibration,'ROOT',root), patch.object(calibration,'BEFORE',before):
                self.assertEqual({'existing.png':gates.sha256(data)},calibration.shared_resource_hashes(resource))
                extra = resource/'additional.png'
                extra.write_bytes(b'extra')
                with self.assertRaises(ValueError):calibration.shared_resource_hashes(resource)
                extra.unlink()
                data.write_bytes(b'changed')
                with self.assertRaises(ValueError):calibration.shared_resource_hashes(resource)
                data.unlink()
                with self.assertRaises(ValueError):calibration.shared_resource_hashes(resource)


if __name__ == '__main__':
    unittest.main()
