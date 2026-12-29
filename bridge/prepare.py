"""Prepara le credenziali e lo schema Actions senza stampare segreti."""

import json
from pathlib import Path
import re
import secrets
import sys


def new_token():
    # Il client scarta il prefisso riservato alle chiavi del fornitore.
    while True:
        token = secrets.token_urlsafe(32)
        if not token.lower().startswith("sk-"):
            return token


def prepare(host, directory):
    host = host.lower()
    label = r"[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?"
    if len(host) > 253 or not re.fullmatch(rf"(?:{label}\.)+{label}", host):
        raise ValueError("Indica il dominio senza schema, porta o percorso")
    schema = json.loads(Path(__file__).with_name("openapi.json").read_text(encoding="utf-8"))
    schema["servers"][0]["url"] = "https://" + host
    directory.mkdir(mode=0o700)
    env = directory / "bridge.env"
    env.touch(mode=0o600, exist_ok=False)
    env.write_text(
        f"BRIDGE_HOST={host}\nDEVICE_TOKEN={new_token()}\nGPT_TOKEN={new_token()}\n",
        encoding="utf-8",
    )
    (directory / "azioni.json").write_text(json.dumps(schema, ensure_ascii=False, indent=2), encoding="utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("Uso: python3 prepare.py dominio.example.invalid")
    try:
        prepare(sys.argv[1], Path(__file__).with_name("secrets"))
    except FileExistsError:
        sys.exit("La cartella secrets esiste già. Credenziali invariate.")
    except ValueError as error:
        sys.exit(str(error))
    print("Configurazione pronta in secrets/bridge.env e schema GPT in secrets/azioni.json.")
