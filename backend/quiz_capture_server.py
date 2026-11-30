"""Local HTTP fixture for reader-to-quiz integration tests. Never calls an AI API."""

import argparse
import json
import threading
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


STATE_LOCK = threading.Lock()
REQUESTS = []
FAIL_FIRST = False
HOLD_REQUESTS = False
RELEASE_EVENT = threading.Event()
RELEASE_EVENT.set()


class Handler(BaseHTTPRequestHandler):
    def _reply(self, status, body):
        payload = json.dumps(body, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def _read_json(self):
        size = int(self.headers.get("Content-Length", "0"))
        if size <= 0 or size > 100_000:
            raise ValueError("Invalid request size")
        return json.loads(self.rfile.read(size).decode("utf-8"))

    def do_GET(self):
        if self.path == "/health":
            return self._reply(200, {"status": "ok"})
        if self.path == "/test/requests":
            with STATE_LOCK:
                requests = [dict(request) for request in REQUESTS]
            return self._reply(200, {"requests": requests})
        return self._reply(404, {"error": "Unknown endpoint"})

    def do_POST(self):
        global FAIL_FIRST, HOLD_REQUESTS, RELEASE_EVENT

        if self.path == "/test/reset":
            try:
                body = self._read_json()
            except (ValueError, UnicodeDecodeError, json.JSONDecodeError):
                return self._reply(400, {"error": "Invalid JSON request"})
            if not isinstance(body, dict):
                return self._reply(400, {"error": "Expected a JSON object"})
            with STATE_LOCK:
                REQUESTS.clear()
                FAIL_FIRST = body.get("failFirst") is True
                HOLD_REQUESTS = body.get("hold") is True
                if HOLD_REQUESTS:
                    RELEASE_EVENT = threading.Event()
                else:
                    RELEASE_EVENT = threading.Event()
                    RELEASE_EVENT.set()
            return self._reply(200, {"status": "reset"})

        if self.path == "/test/release":
            with STATE_LOCK:
                RELEASE_EVENT.set()
            return self._reply(200, {"status": "released"})

        if self.path != "/generate":
            return self._reply(404, {"error": "Unknown endpoint"})
        if self.headers.get_content_type() != "application/json":
            return self._reply(415, {"error": "Send application/json"})

        try:
            body = self._read_json()
        except (ValueError, UnicodeDecodeError, json.JSONDecodeError):
            return self._reply(400, {"error": "Invalid JSON request"})
        passage = body.get("passage") if isinstance(body, dict) else None
        if not isinstance(passage, str) or not passage.strip():
            return self._reply(400, {"error": "Send nonempty passage text"})

        with STATE_LOCK:
            REQUESTS.append({"passage": passage, "words": len(passage.split())})
            request_number = len(REQUESTS)
            fail_this_request = FAIL_FIRST and request_number == 1
            hold_this_request = HOLD_REQUESTS
            release_event = RELEASE_EVENT
            count = len(REQUESTS)
            word_count = len(passage.split())

        print(f"Captured request {count}: {word_count} words", flush=True)
        if fail_this_request:
            return self._reply(503, {"error": "Simulated temporary failure"})
        if hold_this_request and not release_event.wait(timeout=120):
            return self._reply(504, {"error": "Test release timed out"})

        return self._reply(
            200,
            {
                "questionId": str(uuid.uuid4()),
                "question": "Which letter came second?",
                "options": ["a", "b", "c", "d"],
                "correctIndex": 1,
                "explanation": "It was b.",
            },
        )

    def log_message(self, format, *args):
        # Avoid logging request content, which may contain book passages.
        return


def main():
    parser = argparse.ArgumentParser(description="Run the local quiz HTTP test fixture.")
    parser.add_argument("--port", type=int, default=18081)
    args = parser.parse_args()
    server = ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    print(f"Quiz capture test server listening on http://127.0.0.1:{args.port}", flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()


if __name__ == "__main__":
    main()
