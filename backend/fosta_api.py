"""FOSTA API client. Run this file for a one-request smoke test."""
import argparse
import getpass
import json
import os
import time
from dataclasses import dataclass
from urllib.error import HTTPError, URLError
from urllib.request import Request, build_opener

from demo import NoRedirect

FOSTA_BASE_URL = "https://codex.fosta.app/v1"
FOSTA_MODEL = "gpt-6.2-sol"
EFFORTS = ("none", "low", "medium", "high", "xhigh", "max")
TIERS = ("default", "fast", "ultrafast")


def add_fosta_options(parser: argparse.ArgumentParser) -> None:
    parser.add_argument("--model", default=FOSTA_MODEL, help="FOSTA model ID")
    parser.add_argument("--thinking", choices=EFFORTS, help="FOSTA reasoning effort")
    parser.add_argument("--service-tier", choices=TIERS, help="FOSTA processing speed")


@dataclass(frozen=True)
class FostaOptions:
    model: str = FOSTA_MODEL
    thinking: str | None = None
    service_tier: str | None = None


class FostaError(Exception):
    pass


def complete(prompt: str, api_key: str, options: FostaOptions = FostaOptions()) -> tuple[str, str]:
    payload = {"model": options.model, "stream": False}
    use_responses = options.service_tier == "ultrafast"
    if use_responses:
        route = "/responses"
        payload["input"] = prompt
        if options.thinking:
            payload["reasoning"] = {"effort": options.thinking}
    else:
        route = "/chat/completions"
        payload["messages"] = [{"role": "user", "content": prompt}]
        if options.thinking:
            payload["reasoning_effort"] = options.thinking
    if options.service_tier:
        payload["service_tier"] = options.service_tier
    request = Request(
        FOSTA_BASE_URL + route,
        data=json.dumps(payload, ensure_ascii=False).encode("utf-8"),
        headers={"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"},
    )
    try:
        with build_opener(NoRedirect()).open(request, timeout=120) as response:
            data = json.load(response)
    except HTTPError as error:
        raise FostaError(f"FOSTA returned HTTP {error.code}.") from None
    except URLError as error:
        if isinstance(error.reason, TimeoutError):
            raise TimeoutError("FOSTA timed out.") from None
        raise FostaError("Could not connect to FOSTA.") from None
    except ValueError:
        raise FostaError("FOSTA did not return valid JSON.") from None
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
    tier = reported_tier if reported_tier in (*TIERS, "priority", "auto", "flex", "scale") else "unreported"
    return content.replace(api_key, "[REDACTED]"), tier


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Send one request to FOSTA.")
    add_fosta_options(parser)
    args = parser.parse_args()
    options = FostaOptions(args.model, args.thinking, args.service_tier)
    key = os.environ.get("FOSTA_API_KEY", "").strip() or getpass.getpass("FOSTA API key: ").strip()
    if not key:
        raise SystemExit("Missing FOSTA API key.")
    start = time.monotonic()
    try:
        answer, tier = complete("Reply with exactly: Book Quest OK", key, options)
    except (FostaError, TimeoutError) as error:
        raise SystemExit(str(error)) from None
    print(answer)
    print(f"{options.model} | tier requested: {options.service_tier or 'provider default'}"
          f" | tier reported: {tier} | {time.monotonic() - start:.1f}s")
