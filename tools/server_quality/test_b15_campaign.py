"""Garante interrupção e comparabilidade sem iniciar JVMs ou simular aceite de desempenho."""
import json
from pathlib import Path
from types import SimpleNamespace
import tempfile
import unittest
from unittest.mock import patch

import run_b15_campaign as campaign


class CampaignControlTest(unittest.TestCase):
    def test_stops_before_measurement_when_sources_change(self):
        with tempfile.TemporaryDirectory(dir=campaign.ROOT / ".task-checkpoints") as temporary:
            output = Path(temporary) / "campaign"
            args = ["campaign", "--stage", "matrix", "--output", str(output)]
            with patch("sys.argv", args), patch.object(campaign, "source_hashes", side_effect=[{"source": "old"}, {"source": "new"}]), patch.object(campaign.subprocess, "run") as execute:
                with self.assertRaises(RuntimeError):
                    campaign.main()
            execute.assert_not_called()
            self.assertEqual("STOPPED_SOURCE_CHANGED", json.loads((output / "campaign.json").read_text())["state"])

    def test_failure_does_not_start_another_cell_or_retry(self):
        with tempfile.TemporaryDirectory(dir=campaign.ROOT / ".task-checkpoints") as temporary:
            output = Path(temporary) / "campaign"
            args = ["campaign", "--stage", "matrix", "--output", str(output)]
            with patch("sys.argv", args), patch.object(campaign, "source_hashes", return_value={"source": "fixed"}), patch.object(campaign.subprocess, "run", side_effect=[SimpleNamespace(returncode=0), SimpleNamespace(returncode=2)]) as execute:
                with self.assertRaises(SystemExit) as error:
                    campaign.main()
            self.assertEqual(2, error.exception.code)
            self.assertEqual(2, execute.call_count)
            manifest = json.loads((output / "campaign.json").read_text())
            self.assertEqual("STOPPED_ON_FAILURE", manifest["state"])
            self.assertEqual(1, len(manifest["cells"]))

    def test_matrix_has_three_repetitions_for_each_frequency_profile(self):
        with tempfile.TemporaryDirectory(dir=campaign.ROOT / ".task-checkpoints") as temporary:
            output = Path(temporary) / "campaign"
            args = ["campaign", "--stage", "matrix", "--output", str(output)]
            with patch("sys.argv", args), patch.object(campaign, "source_hashes", return_value={"source": "fixed"}), patch.object(campaign.subprocess, "run", return_value=SimpleNamespace(returncode=0)) as execute:
                campaign.main()
            self.assertEqual(36, execute.call_count)
            manifest = json.loads((output / "campaign.json").read_text())
            self.assertEqual({(hz, profile) for hz in (10, 15, 30) for profile in ("NN", "NL", "NP", "LL", "PP", "NR")},
                             {(cell["hz"], cell["profile"]) for cell in manifest["cells"]})
            for cell in manifest["cells"]:
                command = cell["command"]
                self.assertEqual("3", command[command.index("--repetitions") + 1])
                self.assertIn("--include-application8", command)
            self.assertEqual("EXECUTED_REQUIRES_REVIEW", manifest["state"])


if __name__ == "__main__":
    unittest.main()
