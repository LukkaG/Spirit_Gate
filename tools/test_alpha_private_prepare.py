"""Verifica recusas da preparação offline sem executar rede ou comandos gerados."""
import copy
import json
from pathlib import Path
import tempfile
import unittest

from alpha_private_prepare import prepare, validate


class PrivatePreparationTest(unittest.TestCase):
    def setUp(self):
        # Endereços são fixtures sintéticas; nunca usados para conexão ou ativação.
        self.config = dict(serverIp="10.81.92.3", connectorIp="10.81.92.4", route="10.81.92.3/32",
                           port=54557, interface="alpha0", identities=["guest@invalid.test"],
                           serverSha256="0" * 64, serverJar="/isolated/server.jar",
                           tokenFile="/isolated/token", runtimeDir="/isolated/runtime")

    def test_rejects_public_loopback_wildcard_and_network_route(self):
        for address in ("0.0.0.0", "127.0.0.1", "192.0.2.1", "8.8.8.8", "::1", "server.local"):
            candidate = self.config | {"serverIp": address, "route": address + "/32"}
            with self.subTest(address=address), self.assertRaises(ValueError):
                validate(candidate)
        for change in ({"route": "10.81.92.0/24"}, {"port": 22}, {"identities": []},
                       {"interface": 'eth0"; flush ruleset'}, {"serverSha256": "bad"}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                validate(self.config | change)

    def test_generates_exact_route_and_deny_policy_without_overwrite(self):
        with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parents[1] / ".task-checkpoints") as folder:
            destination = Path(folder) / "prepared"
            prepare(copy.deepcopy(self.config), destination)
            policy = json.loads((destination / "policies-review.json").read_text(encoding="utf-8"))
            self.assertEqual([self.config["route"]], policy["splitTunnelsInclude"])
            self.assertEqual("Allow", policy["rulesInOrder"][0]["action"])
            self.assertEqual("Block", policy["rulesInOrder"][1]["action"])
            self.assertEqual("all_including_missing", policy["rulesInOrder"][1]["identities"])
            review = policy['privateApplicationReview']
            self.assertTrue(review['requireMfaAtIdentityProvider'])
            self.assertEqual(self.config['identities'], review['allowOnlyIdentities'])
            self.assertTrue(review['denyOtherDestinationsAndPorts'])
            self.assertFalse(review['homeLanSshDatabaseAllowed'])
            self.assertFalse(review['ipv6RoutesAllowed'])
            self.assertIn('stop_connector_and_game_for_immediate_revocation', review['revocation'])
            startup = (destination / "start-authorized.sh").read_text(encoding="utf-8")
            self.assertNotIn(b"\r", (destination / "start-authorized.sh").read_bytes())
            self.assertLess(startup.index("ORIGIN_VERIFIED"), startup.index("cloudflared tunnel --metrics"))
            self.assertIn("--token-file", startup)
            self.assertNotIn("--token ", startup)
            self.assertIn("trap cleanup EXIT INT TERM", startup)
            firewall = (destination / "firewall-review.nft").read_text(encoding="utf-8")
            self.assertIn("ip daddr 10.81.92.3 drop", firewall)
            self.assertLess(firewall.index("tcp dport 54557 accept"), firewall.index("ip daddr 10.81.92.3 drop"))
            self.assertEqual(4, len(json.loads((destination / "sha256.json").read_text())))
            with self.assertRaises(FileExistsError):
                prepare(self.config, destination)


if __name__ == "__main__":
    unittest.main()
