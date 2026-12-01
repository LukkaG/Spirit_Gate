"""Prepara operação privada offline; nunca instala, configura conta ou abre túnel."""
from __future__ import annotations

import argparse
import hashlib
import ipaddress
import json
from pathlib import Path
import re
import shlex

PRIVATE = tuple(ipaddress.ip_network(n) for n in ("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16"))


def private_ip(value: str) -> str:
    """Aceita somente endereço RFC1918 literal; não resolve DNS nem escolhe exemplos."""
    address = ipaddress.IPv4Address(value)
    if not any(address in network for network in PRIVATE):
        raise ValueError("Destino deve ser IPv4 RFC1918 real do ambiente isolado")
    return str(address)


def validate(config: dict) -> dict:
    """Recusa configuração incompleta ou capaz de ampliar a superfície aprovada."""
    result = dict(config)
    result["serverIp"] = private_ip(config["serverIp"])
    result["connectorIp"] = private_ip(config["connectorIp"])
    if config["route"] != result["serverIp"] + "/32" or config["port"] != 54557:
        raise ValueError("Somente a rota exclusiva /32 e TCP 54557 são permitidos")
    if not re.fullmatch(r"[a-zA-Z0-9_.-]{1,15}", config["interface"]):
        raise ValueError("Interface inválida")
    if not config["identities"] or not all(re.fullmatch(r"[^\s@]+@[^\s@]+", item) for item in config["identities"]):
        raise ValueError("Informe identidades individuais; grupos genéricos não são aceitos")
    if len(set(config["identities"])) != len(config["identities"]):
        raise ValueError("Identidade duplicada")
    if not re.fullmatch(r"[a-f0-9]{64}", config["serverSha256"]):
        raise ValueError("SHA-256 inválido")
    for key in ("serverJar", "tokenFile", "runtimeDir"):
        if not isinstance(config[key], str) or not config[key].startswith("/") or "\n" in config[key]:
            raise ValueError("Caminhos Linux absolutos são obrigatórios")
    return result


def prepare(config: dict, destination: Path) -> None:
    """Gera arquivos novos revisáveis; não aplica firewall nem efetua chamadas de rede."""
    c = validate(config)
    destination.mkdir(parents=True, exist_ok=False)
    policies = {
        "status": "PROPOSTA_OFFLINE_NAO_APLICADA", "route": c["route"],
        "splitTunnelsInclude": [c["route"]], "gatewayTcpProxyRequired": True,
        "privateApplicationReview": {
            "destination": c["route"], "tcpPort": 54557,
            "allowOnlyIdentities": c["identities"], "requireMfaAtIdentityProvider": True,
            "denyUnlistedIdentitiesIncludingMissing": True,
            "denyOtherDestinationsAndPorts": True, "publicHostname": None,
            "ipv6RoutesAllowed": False, "homeLanSshDatabaseAllowed": False,
            "revocation": ["remove_identity_allow", "revoke_device_and_sessions",
                           "stop_connector_and_game_for_immediate_revocation", "verify_new_and_existing_flows"],
            "activationBlockedUntil": ["C1.1", "C2_negative_tests", "explicit_infrastructure_authorization"],
        },
        "rulesInOrder": [
            {"action": "Allow", "identities": c["identities"], "destination": c["route"], "protocol": "TCP", "port": 54557},
            {"action": "Block", "destinations": [str(n) for n in PRIVATE], "identities": "all_including_missing", "protocols": "all"},
        ],
        "warning": "Especificação para revisão humana, não payload de API. Conferir regras globais anteriores e IPv6. Não criar outra rota.",
    }
    (destination / "policies-review.json").write_text(json.dumps(policies, indent=2, ensure_ascii=False), encoding="utf-8")
    # Esta tabela pertence somente à interface isolada; não substitui isolamento de saída do conector.
    firewall = f'''# REVISAR antes de aplicar; nenhuma regra foi instalada pelo preparador.
table inet spiritgate_alpha {{
 chain input {{
  type filter hook input priority -10; policy accept;
  iifname "{c['interface']}" ip saddr {c['connectorIp']} ip daddr {c['serverIp']} tcp dport 54557 accept
  ip daddr {c['serverIp']} drop
  iifname "{c['interface']}" drop
 }}
 chain forward {{
  type filter hook forward priority -10; policy accept;
  ip daddr {c['serverIp']} drop
  iifname "{c['interface']}" drop
  oifname "{c['interface']}" drop
 }}
}}
'''
    (destination / "firewall-review.nft").write_text(firewall, encoding="utf-8", newline="\n")
    q = shlex.quote
    # O operador executa em primeiro plano; os filhos pertencem a esta invocação e nunca usam PID histórico.
    startup = f'''#!/usr/bin/env bash
set -euo pipefail
umask 077
# Somente após C1.1 aprovada, autorização de ativação e negativas de isolamento.
test "${{1:-}}" = --activation-authorized || {{ echo 'Requer autorização específica e C1.1 aprovada.' >&2; exit 2; }}
jar={q(c['serverJar'])}
token={q(c['tokenFile'])}
runtime={q(c['runtimeDir'])}
test -f "$jar" && test -f "$token"
test "$(sha256sum "$jar" | cut -d' ' -f1)" = {q(c['serverSha256'])}
test "$(stat -c %a "$token")" = 600
test "$(stat -c %u "$token")" = "$(id -u)"
ip -4 -o address show dev {q(c['interface'])} | awk '{{print $4}}' | cut -d/ -f1 | grep -Fxq {q(c['serverIp'])}
command -v java >/dev/null
command -v cloudflared >/dev/null
cloudflared tunnel run --help | grep -q -- --token-file
mkdir -p "$runtime/home" "$runtime/logs"
children=()
cleanup() {{
 trap - EXIT INT TERM
 for child in "${{children[@]}}"; do kill -TERM "$child" 2>/dev/null || true; done
 for child in "${{children[@]}}"; do wait "$child" 2>/dev/null || true; done
}}
trap cleanup EXIT INT TERM
java -Xms64m -Xmx256m -XX:+UseG1GC -Djava.awt.headless=true \\
 -Duser.home="$runtime/home" -Dspiritgate.logs.dir="$runtime/logs" \\
 -Xlog:gc*:file="$runtime/gc-%t.log":time,uptime,level,tags \\
 -jar "$jar" --baseline-content --bind {q(c['serverIp'])} --allow-lan --port 54557 &
children+=("$!")
# Nenhum túnel é iniciado até o operador verificar o processo e o bootstrap 6/7.
echo 'Verifique bootstrap 6/7 local, listener exclusivo, firewall e políticas. Digite ORIGIN_VERIFIED para iniciar o conector.' >&2
read -r confirmation </dev/tty
test "$confirmation" = ORIGIN_VERIFIED
kill -0 "${{children[0]}}"
cloudflared tunnel --metrics 127.0.0.1:20241 run --token-file "$token" &
children+=("$!")
wait -n "${{children[@]}}"
# Qualquer saída encerra os dois processos. Não há reinício automático.
'''
    (destination / "start-authorized.sh").write_text(startup, encoding="utf-8", newline="\n")
    (destination / "stop-procedure.txt").write_text(
        "No terminal da invocação, Ctrl+C encerra conector e Java por SIGTERM.\n"
        "Não usar pkill/killall. Confirmar ambos encerrados e ausência do listener 54557 com ss -ltnp.\n"
        "Para revogação imediata, bloquear identidade e inscrição; revogar sessões/dispositivo; encerrar esta invocação; testar recusa antes de reabrir.\n",
        encoding="utf-8")
    manifest = {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in destination.iterdir()}
    (destination / "sha256.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")


def main() -> None:
    """Exige configuração fornecida pelo operador; não contém endpoint de exemplo executável."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    prepare(json.loads(args.config.read_text(encoding="utf-8-sig")), args.output)


if __name__ == "__main__":
    main()
