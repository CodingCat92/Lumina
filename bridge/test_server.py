"""Prove senza rete esterna. Il protocollo HTTP usa socket locali anonimi."""

import contextlib
import io
import json
from pathlib import Path
import socket
from tempfile import TemporaryDirectory
from threading import Event, Thread
from types import SimpleNamespace
import unittest
from unittest.mock import patch
from uuid import uuid4

import prepare
import server


DEVICE = "d" * 40
GPT = "g" * 40
API = "sk-dummy-server"
ENV = dict(DEVICE_TOKEN=DEVICE, GPT_TOKEN=GPT, OPENAI_API_KEY=API, BRIDGE_HOST="example.invalid")
ID = str(uuid4())
REQUEST = {"id": ID, "prompt": "Crea una lettura sulla gravità."}
SCRIPT = "@LUMINA 2\n@LETTURA Orbite\nLa gravità attrae i corpi.\n@FINE_LETTURA\n@FINE_LUMINA"
ASK = "/v1/generate"
SHARE = "/v1/requests"
POLL = SHARE + "/" + ID
ACTION = "/v1/actions/" + ID


def provider(text=SCRIPT, status="completed"):
    return server.encode({"status": status, "output": [
        {"type": "reasoning"},
        {"type": "message", "role": "assistant", "content": [
            {"type": "output_text", "text": text},
        ]},
    ]})


class BridgeTest(unittest.TestCase):
    def setUp(self):
        self.app = server.Bridge(ENV)
        self.tls = self.enterContext(patch("server.client.HTTPSConnection"))
        self.provider = self.tls.return_value.getresponse.return_value
        self.provider.status = 200
        self.provider.read.return_value = provider()

    def call(self, path, body=None, token=DEVICE, status=200, extra="", mime="application/json"):
        method = "GET" if body is None else "POST"
        if isinstance(body, bytes):
            data = body
        else:
            data = b"" if body is None else server.encode(body)
        headers = (
            f"{method} {path} HTTP/1.1\r\nHost: example.invalid\r\n"
            f"Authorization: Bearer {token}\r\n{extra}Content-Type: {mime}\r\n"
            f"Content-Length: {len(data)}\r\n\r\n"
        ).encode()
        # Un thread evita il blocco se la risposta supera il buffer del socket.
        peer, app = socket.socketpair()
        with peer, app:
            runner = Thread(target=server.Handler, args=(app, ("local", 0), SimpleNamespace(bridge=self.app)))
            runner.start()
            peer.settimeout(3)
            peer.sendall(headers + data)
            peer.shutdown(socket.SHUT_WR)
            with peer.makefile("rb") as stream:
                line = stream.readline()
                self.assertEqual(int(line.split()[1]), status, line)
                result = server.client.parse_headers(stream)
                self.assertEqual(result["Cache-Control"], "no-store")
                raw = stream.read(int(result["Content-Length"]))
            runner.join(3)
        for credential in (DEVICE, GPT, API):
            self.assertNotIn(credential.encode(), raw)
        return json.loads(raw)

    def test_strict_separate_credentials(self):
        for change in ({"DEVICE_TOKEN": ""}, {"GPT_TOKEN": DEVICE}, {"OPENAI_API_KEY": DEVICE},
                       {"DEVICE_TOKEN": "sk-" + DEVICE}, {"GPT_TOKEN": "", "OPENAI_API_KEY": ""}):
            with self.subTest(change=list(change)), self.assertRaises(ValueError):
                server.Bridge(ENV | change)
        for path, body, token in [(ASK, REQUEST, GPT), (SHARE, REQUEST, GPT), (POLL, None, GPT),
                                  (ACTION, None, DEVICE), (ACTION, {"text": SCRIPT}, DEVICE),
                                  (ASK, REQUEST, API), (SHARE, REQUEST, "")]:
            self.call(path, body, token, 401)
        self.tls.assert_not_called()

    def test_modes_opt_in(self):
        self.app = server.Bridge({"DEVICE_TOKEN": DEVICE, "GPT_TOKEN": GPT})
        self.call(ASK, REQUEST, status=503)
        self.call(SHARE, REQUEST)
        self.app = server.Bridge({"DEVICE_TOKEN": DEVICE, "OPENAI_API_KEY": API})
        self.call(SHARE, REQUEST, status=503)
        self.call(ACTION, token="", status=401)
        self.tls.assert_not_called()

    def test_actions_exchange_idempotent(self):
        for _ in range(2):
            self.assertEqual(self.call(SHARE, REQUEST), {"id": ID})
        self.assertEqual(self.call(POLL, status=202), {"id": ID})
        self.assertEqual(self.call(ACTION, token=GPT), REQUEST)
        self.call(ACTION, {"text": "spiegazione"}, GPT, 400)
        for _ in range(2):
            self.assertEqual(self.call(ACTION, {"text": SCRIPT}, GPT), {"id": ID})
            self.assertEqual(self.call(POLL), {"id": ID, "text": SCRIPT})
        self.call(ACTION, token=GPT, status=409)
        self.call(ACTION, {"text": SCRIPT.replace("Orbite", "Terra")}, GPT, 409)
        self.call(SHARE, REQUEST | {"prompt": "Altro"}, status=409)
        self.call(ASK, REQUEST, status=409)
        self.assertIsNone(self.app.entries[ID].prompt)
        self.tls.assert_not_called()

    def test_expiry_not_extended(self):
        with patch("server.time.monotonic", return_value=0) as clock:
            self.call(SHARE, REQUEST)
            clock.return_value = server.TTL - 1
            self.call(SHARE, REQUEST)
            clock.return_value = server.TTL
            self.call(POLL, status=404)
            self.call(ACTION, {"text": SCRIPT}, GPT, 404)
            self.assertFalse(self.app.entries)

    def test_generate_single_call_and_privacy(self):
        for _ in range(2):
            self.assertEqual(self.call(ASK, REQUEST), {"id": ID, "text": SCRIPT})
        self.call(ASK, REQUEST | {"prompt": "Altro"}, status=409)
        self.call(SHARE, REQUEST, status=409)
        self.call(ACTION, token=GPT, status=404)
        self.call(POLL, status=404)
        self.tls.assert_called_once_with("api.openai.com", timeout=120)
        connection = self.tls.return_value
        connection.request.assert_called_once()
        method, path, data, headers = connection.request.call_args.args
        self.assertEqual((method, path), ("POST", "/v1/responses"))
        self.assertEqual(headers["Authorization"], "Bearer " + API)
        self.assertEqual(json.loads(data)["input"], REQUEST["prompt"])
        self.assertIs(json.loads(data)["store"], False)
        for private in [DEVICE, GPT, API, ID]:
            self.assertNotIn(private.encode(), data)
        self.assertIsNone(self.app.entries[ID].prompt)

    def test_duplicate_while_provider_busy(self):
        started, finish = Event(), Event()

        def wait(*args):
            started.set()
            finish.wait(3)
            return provider()

        self.provider.read.side_effect = wait
        output = []
        first = Thread(target=lambda: output.append(self.call(ASK, REQUEST)))
        first.start()
        self.assertTrue(started.wait(2))
        try:
            self.call(ASK, REQUEST, status=409)
        finally:
            finish.set()
            first.join(3)
        self.assertEqual(output, [{"id": ID, "text": SCRIPT}])
        self.tls.assert_called_once()

    def test_provider_errors_are_private_and_cached(self):
        self.provider.read.side_effect = TimeoutError(API)
        capture = io.StringIO()
        with contextlib.redirect_stderr(capture):
            for _ in range(2):
                self.call(ASK, REQUEST, status=504)
        self.tls.assert_called_once()
        self.assertEqual(capture.getvalue(), "")

    def test_reject_incomplete_or_malformed_output(self):
        for result in (b"{}", b"broken", provider("markdown"), provider(status="incomplete"),
                       provider(""), provider("x" * (server.SCRIPT_LIMIT + 1))):
            self.provider.read.return_value = result
            self.call(ASK, REQUEST | {"id": str(uuid4())}, status=502)

    def test_credential_echo_blocked(self):
        self.call(ASK, REQUEST | {"prompt": DEVICE}, status=400)
        self.call(SHARE, REQUEST | {"prompt": API}, status=400)
        self.tls.assert_not_called()
        self.call(SHARE, REQUEST)
        self.call(ACTION, {"text": SCRIPT.replace("Orbite", GPT)}, GPT, 400)
        self.provider.read.return_value = provider(SCRIPT.replace("Orbite", API))
        self.call(ASK, REQUEST | {"id": str(uuid4())}, status=502)

    def test_upstream_redirect_not_followed(self):
        self.provider.status = 302
        self.call(ASK, REQUEST, status=502)
        self.tls.assert_called_once()
        self.provider.read.assert_not_called()

    def test_limit_utf8(self):
        prompt = "à" * 32000
        self.call(SHARE, REQUEST | {"prompt": prompt + "a"}, status=413)
        self.call(SHARE, REQUEST | {"prompt": prompt})
        size = server.SCRIPT_LIMIT - len(SCRIPT.encode())
        script = SCRIPT.replace("Orbite", "Orbite" + "è" * (size // 2) + "a" * (size % 2))
        self.call(ACTION, {"text": script + " "}, GPT, 413)
        self.call(ACTION, {"text": script}, GPT)
        self.assertEqual(self.call(POLL)["text"], script)

    def test_invalid_body_and_headers(self):
        for body in [REQUEST | {"id": "NOT-AN-ID"}, REQUEST | {"prompt": " "},
                     REQUEST | {"extra": "no"}, b'{"id":1,"id":2}', b'\xff', b'[]',
                     b'{"id":"' + ID.encode() + b'","prompt":"\\ud800"}']:
            self.call(ASK, body, status=400)
        self.call(ASK, REQUEST, extra="Origin: https://example.invalid\r\n", status=403)
        self.call(ASK, REQUEST, extra="Host: another.invalid\r\n", status=403)
        self.call(ASK, REQUEST, extra="Authorization: Bearer a\r\n", status=401)
        self.call(ASK, REQUEST, extra="Content-Length: 1\r\n", status=400)
        self.call(ASK, REQUEST, extra="Transfer-Encoding: chunked\r\n", status=400)
        self.call(ASK, REQUEST, mime="text/plain", status=415)
        self.call(ASK + "?id=test", REQUEST, status=404)
        self.tls.assert_not_called()

    def test_capacity_preserves_cache(self):
        with patch("server.MAX_REQUESTS", 1):
            self.call(ASK, REQUEST)
            self.call(ASK, REQUEST | {"id": str(uuid4())}, status=429)
            self.call(ASK, REQUEST)
        self.tls.assert_called_once()

    def test_long_course(self):
        with patch("server.time.monotonic", return_value=0) as clock:
            for index in range(180):
                clock.return_value = index * 10.2
                status, result = self.app.submit(str(uuid4()), REQUEST["prompt"], "generate")
                self.assertEqual(status, 200)
                self.assertEqual(result["text"], SCRIPT)
        self.assertEqual(self.tls.call_count, 180)

    def test_rate_limit_new_api_calls_only(self):
        for _ in range(6):
            self.call(ASK, REQUEST | {"id": str(uuid4())})
        self.call(ASK, REQUEST, status=429)
        self.call(SHARE, REQUEST)
        self.assertEqual(self.tls.call_count, 6)

    def test_private_setup(self):
        with TemporaryDirectory(dir=Path(__file__).parent) as tmp:
            directory = Path(tmp) / "secrets"
            with self.assertRaises(ValueError):
                prepare.prepare("https://example.invalid/path", directory)
            prepare.prepare("test.example.invalid", directory)
            env_file = directory / "bridge.env"
            self.assertEqual(directory.stat().st_mode & 0o777, 0o700)
            self.assertEqual(env_file.stat().st_mode & 0o777, 0o600)
            env = dict(line.split("=", 1) for line in env_file.read_text().splitlines())
            bridge = server.Bridge(env)
            self.assertFalse(bridge.key)
            schema = (directory / "azioni.json").read_text(encoding="utf-8")
            self.assertEqual(json.loads(schema)["servers"][0]["url"], "https://" + bridge.host)
            self.assertNotIn(bridge.gpt, schema)
            self.assertNotIn(bridge.device, schema)
            with self.assertRaises(FileExistsError):
                prepare.prepare("other.example.invalid", directory)
            self.assertIn(bridge.device, env_file.read_text())

    def test_schema_has_only_actions(self):
        schema = json.loads(Path(__file__).with_name("openapi.json").read_text())
        self.assertEqual(set(schema["paths"]), {"/v1/actions/{id}"})
        methods = schema["paths"]["/v1/actions/{id}"]
        self.assertEqual(methods["get"]["operationId"], "leggiRichiesta")
        self.assertEqual(methods["post"]["operationId"], "consegnaScript")
        self.assertEqual(schema["servers"][0]["url"], "https://bridge.example.invalid")


if __name__ == "__main__":
    unittest.main()
