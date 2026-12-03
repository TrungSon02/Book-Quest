"""Local Book Quest API for UC-007. Start with python quiz_server.py."""
import argparse
import getpass
import json
import os
import subprocess
import time
import uuid
from collections import deque
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from tempfile import TemporaryDirectory
from threading import BoundedSemaphore

from demo import (XINGCHI_CLI_MODEL, call_xingchi_cli, check_quiz, check_selection,
                  parse_result, prepare_passage)
from fosta_api import FostaError, FostaOptions, add_fosta_options, complete

ROOT = Path(__file__).resolve().parent
SELECT = (ROOT / "prompts/select_en.txt").read_text(encoding="utf-8-sig")
GENERATE = (ROOT / "prompts/generate_en.txt").read_text(encoding="utf-8-sig")
AVAILABLE = BoundedSemaphore(1)


def generate(passage, fosta_key=None, fosta_options=FostaOptions(service_tier="fast")):
    paragraphs, numbered = prepare_passage(passage, max_units=len(passage.split()))
    with TemporaryDirectory() as directory:
        folder = Path(directory)

        def call(prompt, stage):
            if fosta_key:
                started = time.monotonic()
                tier = "unreported"
                try:
                    content, tier = complete(prompt, fosta_key, fosta_options)
                finally:
                    print(f"FOSTA {stage}: requested={fosta_options.service_tier} reported={tier}"
                          f" seconds={time.monotonic() - started:.2f}", flush=True)
                return parse_result(content)
            result, _ = call_xingchi_cli(XINGCHI_CLI_MODEL, prompt, folder, stage, 120)
            return result

        prompt = SELECT.replace("{{PASSAGE}}", numbered)
        selected = call(prompt, "select")
        check_selection(selected, paragraphs)
        if len(selected["evidence"]["quote"].split()) > 45:
            raise ValueError("Selected quotation exceeds the prompt limit.")
        prefix, _, suffix = GENERATE.partition("{{SELECTION}}")
        prompt = prefix + json.dumps(selected, ensure_ascii=False) + suffix.replace("{{PASSAGE}}", numbered)
        quiz = call(prompt, "generate")
        check_quiz(quiz, selected, paragraphs)
    return {"questionId": str(uuid.uuid4()), "question": quiz["question"], "options": quiz["options"],
            "correctIndex": quiz["correct_index"], "explanation": quiz["explanation"]}


class Handler(BaseHTTPRequestHandler):
    fosta_key = None
    fosta_options = FostaOptions(service_tier="fast")
    max_quizzes_per_hour = 30
    generation_starts = deque()

    def reply(self, status, body):
        data = json.dumps(body, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == "/health":
            self.reply(200, {"status": "ok"})
        else:
            self.reply(404, {"error": "Unknown endpoint"})

    def do_POST(self):
        if self.path != "/generate":
            return self.reply(404, {"error": "Unknown endpoint"})
        if self.headers.get_content_type() != "application/json":
            return self.reply(415, {"error": "Send application/json"})
        try:
            size = int(self.headers.get("Content-Length", "0"))
            if size > 100_000:
                return self.reply(413, {"error": "Request exceeds 100000 bytes"})
            if size <= 0:
                raise ValueError()
            body = json.loads(self.rfile.read(size).decode("utf-8"))
            passage = body.get("passage") if isinstance(body, dict) else None
            if not isinstance(passage, str) or len(passage.split()) < 200:
                return self.reply(400, {"error": "Send at least 200 words in passage"})
        except (ValueError, RecursionError):
            return self.reply(400, {"error": "Invalid JSON request"})
        if not self.fosta_key and not os.environ.get("XINGCHI_API_KEY", "").strip():
            return self.reply(503, {"error": "XINGCHI_API_KEY missing on server"})
        if not AVAILABLE.acquire(blocking=False):
            return self.reply(503, {"error": "Another quiz is being generated"})
        started = time.monotonic()
        try:
            # AVAILABLE serializes both admission and generation across request threads.
            while self.generation_starts and self.generation_starts[0] <= started - 3600:
                self.generation_starts.popleft()
            if len(self.generation_starts) >= self.max_quizzes_per_hour:
                return self.reply(429, {"error": "Hourly quiz limit reached"})
            self.generation_starts.append(started)
            result = generate(passage, self.fosta_key, self.fosta_options)
        except (subprocess.TimeoutExpired, TimeoutError):
            return self.reply(504, {"error": "Model timed out"})
        except FostaError as exc:
            print(exc, flush=True)
            return self.reply(502, {"error": "FOSTA could not generate a question"})
        except (ValueError, RuntimeError, OSError) as exc:
            print(f"Generation failed: {type(exc).__name__}", flush=True)
            return self.reply(502, {"error": "Could not generate a valid question"})
        finally:
            print(f"Quiz total seconds={time.monotonic() - started:.2f}", flush=True)
            AVAILABLE.release()
        self.reply(200, result)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Run the Book Quest quiz API.")
    parser.add_argument("--provider", choices=("xingchi-cli", "fosta"), default="fosta")
    add_fosta_options(parser)
    parser.set_defaults(service_tier="fast")
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", type=int, default=8000)
    parser.add_argument("--max-quizzes-per-hour", type=int, default=Handler.max_quizzes_per_hour)
    args = parser.parse_args()
    if args.max_quizzes_per_hour < 1:
        parser.error("--max-quizzes-per-hour must be positive")
    Handler.max_quizzes_per_hour = args.max_quizzes_per_hour
    if args.provider == "fosta":
        Handler.fosta_options = FostaOptions(args.model, args.thinking, args.service_tier)
        Handler.fosta_key = (
            os.environ.get("FOSTA_API_KEY", "").strip() or getpass.getpass("FOSTA API key: ").strip()
        )
        if not Handler.fosta_key:
            parser.error("Missing FOSTA API key.")
        print(f"FOSTA model: {args.model} | thinking: {args.thinking or 'provider default'}"
              f" | tier requested: {args.service_tier or 'provider default'}", flush=True)
    with ThreadingHTTPServer((args.host, args.port), Handler) as server:
        print(f"Book Quest API ({args.provider}): http://{args.host}:{args.port}/health (Ctrl+C to stop)",
              flush=True)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
