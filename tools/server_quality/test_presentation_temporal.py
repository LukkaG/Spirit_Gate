"""Protege o recorte de tempo e a precisão dos eventos diagnósticos JFR."""
import unittest
from analyze_presentation_temporal import analyze, instant_ns, duration_ns


class TemporalTest(unittest.TestCase):
    def test_post_collection_and_partial_capture_are_excluded(self):
        events=[dict(type='spiritgate.Capture',values=dict(instrumentVersion='capture-cpu-bracket-v2',startNs=a,endNs=b))
                for a,b in ((99,150),(100,199),(190,201),(201,250))]
        self.assertEqual(1,analyze(events,100,200)['captureCount'])

    def test_nanosecond_precision_and_timezone_are_preserved(self):
        self.assertEqual(123456789,instant_ns('1970-01-01T00:00:00.123456789Z'))
        self.assertEqual(123456789,instant_ns('1970-01-01T01:00:00.123456789+01:00'))
        self.assertEqual(1234567,duration_ns('PT0.001234567S'))

    def test_old_cpu_observer_and_overflow_are_rejected(self):
        for event in (dict(type='spiritgate.Capture',values=dict(instrumentVersion='v1')),
                      dict(type='spiritgate.CaptureOverflow',values={})):
            with self.subTest(event=event),self.assertRaises(ValueError):analyze([event],0,100)


if __name__=='__main__':unittest.main()
