"""FOSTA API client. Run this file for a one-request smoke test."""
import argparse
import getpass
import json
import os
import re
import time
from dataclasses import dataclass
from urllib.error import HTTPError, URLError
from urllib.request import HTTPRedirectHandler, Request, build_opener

FOSTA_BASE_URL = "https://codex.fosta.app/v1"
FOSTA_MODEL = "gpt-6.2-sol"
EFFORTS = ("none", "low", "medium", "high", "xhigh", "max")
TIERS = ("default", "fast", "ultrafast")
# Fast returns SSE. Bound the visible answer locally without depending on a
# gateway-specific token-budget parameter. Quiz JSON is normally well below this.
MAX_OUTPUT_CHARS = 4096


def add_fosta_options(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--model", default=FOSTA_MODEL, help="FOSTA model ID")
    parser.add_argument("--thinking", choices=EFFORTS, help="FOSTA reasoning effort")
    parser.add_argument("--service-tier", choices=TIERS, help="FOSTA processing speed")


@dataclass(frozen=True)
class FostaOptions:
    model: str = FOSTA_MODEL
    thinking: str | None = None
    service_tier: str | None = None

    @property
    def effort(self):
        if self.model == FOSTA_MODEL:
            if self.thinking == "none":
                raise ValueError(f"{FOSTA_MODEL} requires reasoning effort low or higher.")
            return self.thinking or "medium"
        return self.thinking


class FostaError(Exception):
    pass


class NoRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def http_error_detail(error: HTTPError, api_key: str) -> str:
    try:
        data = json.loads(error.read(8192))
    except (OSError, ValueError):
        return ""
    if not isinstance(data, dict) or not isinstance(data.get("error"), dict):
        return ""
    fields = []
    for name in ("code", "param"):
        value = data["error"].get(name)
        if isinstance(value, str) and api_key not in value and re.fullmatch(r"[a-zA-Z0-9_.-]{1,60}", value):
            fields.append(f"{name}={value}")
    return f" ({', '.join(fields)})" if fields else ""


def read_completion(response):
    if response.headers.get_content_type() != "text/event-stream":
        return json.load(response)
    output_chars = 0
    for line in response:
        if not line.startswith(b"data:"):
            continue
        payload = line[5:].strip()
        if not payload or payload == b"[DONE]":
            continue
        event = json.loads(payload)
        if not isinstance(event, dict):
            raise FostaError("FOSTA returned an invalid stream event.")
        event_type = event.get("type")
        if event_type == "response.output_text.delta":
            delta = event.get("delta")
            if not isinstance(delta, str):
                raise FostaError("FOSTA returned an invalid text delta.")
            output_chars += len(delta)
            if output_chars > MAX_OUTPUT_CHARS:
                raise FostaError("FOSTA exceeded the quiz output limit.")
        if event_type == "response.completed":
            return event.get("response")
        if event_type in ("response.failed", "response.incomplete", "error"):
            raise FostaError(f"FOSTA stream ended with {event_type}.")
    raise FostaError("FOSTA stream ended before the response completed.")


def complete(prompt: str, api_key: str, options: FostaOptions = FostaOptions()) -> tuple[str, str]:
    effort = options.effort
    use_responses = options.service_tier in ("fast", "ultrafast")
    stream = options.service_tier == "fast"
    payload = {"model": options.model, "stream": stream}
    if use_responses:
        route = "/responses"
        payload["input"] = prompt
        if stream:
            payload["input"] = [{"role": "user", "content": [{"type": "input_text", "text": prompt}]}]
            payload["store"] = False
        if effort:
            payload["reasoning"] = {"effort": effort}
    else:
        route = "/chat/completions"
        payload["messages"] = [{"role": "user", "content": prompt}]
        if effort:
            payload["reasoning_effort"] = effort
    if options.service_tier:
        # Codex sends the Fast tier under its compatible wire name.
        payload["service_tier"] = "priority" if stream else options.service_tier
    headers = {"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"}
    if stream:
        headers["Accept"] = "text/event-stream"
    request = Request(
        FOSTA_BASE_URL + route,
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers=headers,
    )
    try:
        with build_opener(NoRedirect()).open(request, timeout=120) as response:
            data = read_completion(response)
    except HTTPError as error:
        with error:
            detail = http_error_detail(error, api_key)
        raise FostaError(f"FOSTA returned HTTP {error.code}{detail}.") from None
    except URLError as error:
        if isinstance(error.reason, TimeoutError):
            raise TimeoutError("FOSTA timed out.") from None
        raise FostaError("Could not connect to FOSTA.") from None
    except ValueError:
        raise FostaError("FOSTA did not return valid JSON.") from None
    if not isinstance(data, dict):
        raise FostaError("FOSTA response has no completion.")
    try:
        if use_responses:
            if data.get("status") not in (None, "completed"):
                raise FostaError("FOSTA did not complete the response.")
            content = "".join(
                part["text"]
                for item in data["output"] if item.get("type") == "message"
                for part in item["content"] if part.get("type") == "output_text"
            )
        else:
            choice = data["choices"][0]
            content = choice["message"]["content"]
            if choice.get("finish_reason") == "length":
                raise FostaError("FOSTA stopped before completing the answer.")
        reported_tier = data.get("service_tier")
    except (IndexError, KeyError, TypeError):
        raise FostaError("FOSTA response has no completion.") from None
    if not isinstance(content, str) or not content.strip():
        raise FostaError("FOSTA returned an empty answer.")
    if len(content) > MAX_OUTPUT_CHARS:
        raise FostaError("FOSTA exceeded the quiz output limit.")
    tier = reported_tier if reported_tier in (*TIERS, "priority", "auto", "flex", "scale") else "unreported"
    return content.replace(api_key, "[REDACTED]"), tier


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Send one request to FOSTA.")
    add_fosta_options(parser)
    args = parser.parse_args()
    options = FostaOptions(args.model, args.thinking, args.service_tier)
    try:
        effort = options.effort
    except ValueError as error:
        parser.error(str(error))
    key = os.environ.get("FOSTA_API_KEY", "").strip() or getpass.getpass("FOSTA API key: ").strip()
    if not key:
        raise SystemExit("Missing FOSTA API key.")
    start = time.monotonic()
    try:
        answer, tier = complete("Reply with exactly: Book Quest OK", key, options)
    except (FostaError, TimeoutError) as error:
        raise SystemExit(str(error)) from None
    print(answer)
    print(f"{options.model} | thinking: {effort or 'provider default'}"
          f" | tier requested: {options.service_tier or 'provider default'}"
          f" | tier reported: {tier} | {time.monotonic() - start:.1f}s")
