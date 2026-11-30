"""Two model calls: select evidence, then check and generate a quiz.

Python 3.11+, standard library only. Use llama.cpp or the configured Xingchi Codex profile.
"""
from __future__ import annotations

import argparse
from datetime import datetime
from html import escape
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
import time
import unicodedata
import urllib.error
import urllib.request
import uuid

HERE = Path(__file__).resolve().parent
XINGCHI_URL = "https://api.xingchiapi.com"
XINGCHI_CLI_MODEL = "gpt-6.1-sol"
STORIES = {
    "tre": ("Cây tre trăm đốt — bản kể lại rút gọn", "cay_tre_tram_dot.txt"),
    "voi": ("Thầy bói xem voi — bản kể lại rút gọn", "thay_boi_xem_voi.txt"),
}


def save_json(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8")


def prepare_passage(text, start=1, max_units=1500):
    """Blank lines delimit paragraphs; a single line break is a wrapped line.

    Units are whitespace-separated strings, NOT linguistic Vietnamese words.
    Keep source paragraph IDs alongside the IDs sent to the model.
    """
    text = unicodedata.normalize("NFC", text.replace("\r\n", "\n").replace("\r", "\n"))
    original = [" ".join(p.split()) for p in re.split(r"\n\s*\n", text.strip()) if p.strip()]
    if not original or not 1 <= start <= len(original) or max_units < 1:
        raise ValueError("Văn bản trống hoặc vị trí bắt đầu/giới hạn không hợp lệ.")
    selected, total = [], 0
    for source_id, paragraph in enumerate(original[start - 1:], start=start):
        units = len(paragraph.split())
        if selected and total + units > max_units:
            break
        if units > max_units:
            raise ValueError("Một đoạn vượt giới hạn. Hãy chia đoạn bằng dòng trống hoặc tăng --max-units.")
        selected.append({"id": len(selected) + 1, "source_paragraph": source_id, "text": paragraph})
        total += units
    numbered = "\n\n".join(f'[{p["id"]}] {p["text"]}' for p in selected)
    return selected, numbered


def parse_result(content):
    if not isinstance(content, str) or not content.strip():
        raise ValueError("Model chưa trả nội dung JSON. Xem phản hồi raw trong thư mục kết quả.")
    content = content.strip()
    if content == "INSUFFICIENT_PASSAGE":
        raise ValueError("Model từ chối vì chưa đủ bằng chứng rõ ràng. Không tạo câu hỏi.")
    if content.startswith("```"):
        content = re.sub(r"\A```(?:json)?\s*", "", content)
        content = re.sub(r"\s*```\Z", "", content)
    result = json.loads(content)
    if not isinstance(result, dict):
        raise ValueError("Kết quả phải là một JSON object.")
    return result


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def check_evidence(evidence, paragraphs):
    if not isinstance(evidence, dict):
        raise ValueError("Thiếu evidence.")
    number, quote = evidence.get("paragraph"), evidence.get("quote")
    texts = {p["id"]: p["text"] for p in paragraphs}
    if (type(number) is not int or number not in texts or not nonempty(quote)
            or quote not in texts[number] or len(quote.split()) > 80):
        raise ValueError("Trích dẫn không khớp nguyên văn/số đoạn hoặc dài quá 80 đơn vị.")


def check_selection(selected, paragraphs):
    check_evidence(selected.get("evidence"), paragraphs)
    if (not nonempty(selected.get("question")) or not nonempty(selected.get("answer_span"))
            or selected["answer_span"] not in selected["evidence"]["quote"]
            or len(selected["answer_span"].split()) > 20):
        raise ValueError("Câu hỏi trống, answer_span quá dài hoặc không nằm nguyên văn trong trích dẫn.")


def check_quiz(quiz, selected, paragraphs):
    check_evidence(quiz.get("evidence"), paragraphs)
    options, index = quiz.get("options"), quiz.get("correct_index")
    if (not nonempty(quiz.get("question")) or not nonempty(quiz.get("explanation"))
            or not isinstance(options, list) or len(options) != 4
            or not all(nonempty(option) for option in options)
            or len({" ".join(o.split()).casefold() for o in options}) != 4
            or type(index) is not int or index not in range(4)):
        raise ValueError("Câu hỏi không đủ bốn lựa chọn riêng biệt hoặc sai định dạng.")
    if quiz["evidence"] != selected["evidence"]:
        raise ValueError("Lượt 2 đã thay đổi bằng chứng của lượt 1.")
    if options[index] != selected["answer_span"]:
        raise ValueError("Đáp án đúng đã bị thay đổi so với answer_span đã đối chiếu.")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def request_json(base_url, route, timeout, *, api_key=None, payload=None):
    headers = {"Content-Type": "application/json"}
    if api_key:
        if base_url != XINGCHI_URL:
            raise ValueError("Key Xingchi chỉ được gửi đến địa chỉ API Xingchi đã cấu hình.")
        headers["Authorization"] = f"Bearer {api_key}"
    body = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
    request = urllib.request.Request(base_url + route, data=body, headers=headers)
    open_request = urllib.request.build_opener(NoRedirect()).open if api_key else urllib.request.urlopen
    with open_request(request, timeout=timeout) as response:
        data = json.load(response)
    # Keep credentials out of saved responses even if a provider echoes a header value.
    if api_key:
        data = json.loads(json.dumps(data, ensure_ascii=False).replace(api_key, "[REDACTED]"))
    return data


def http_hint(code):
    return {400: "API từ chối payload hoặc tham số của model.",
            401: "Xingchi chưa chấp nhận key.", 402: "Kiểm tra số dư hoặc quota Xingchi.",
            403: "Key không có quyền gọi endpoint/model này.",
            404: "Không tìm thấy endpoint hoặc model.",
            429: "Kiểm tra giới hạn lượt gọi hoặc quota Xingchi."}.get(code, "Kiểm tra trạng thái dịch vụ.")


def xingchi_error_hint(error):
    try:
        code = json.loads(error.read(8192))["error"]["code"]
    except (OSError, ValueError, KeyError, TypeError):
        code = None
    if code == "client_not_allowed":
        return "client_not_allowed: Xingchi chặn script và SDK gọi trực tiếp."
    return http_hint(error.code)


def call_model(base_url, model, prompt, run_dir, stage, timeout, max_tokens, api_key=None):
    if api_key:
        route = "/v1/responses"
        payload = {"model": model, "input": prompt, "max_output_tokens": max_tokens,
                   "stream": False, "store": False}
    else:
        route = "/v1/chat/completions"
        payload = {"model": model, "messages": [{"role": "user", "content": prompt}],
                   "temperature": 0, "seed": 42, "max_tokens": max_tokens, "stream": False}
    save_json(run_dir / f"{stage}_request.json", payload)
    started = time.perf_counter()
    for attempt in range(1 if api_key else 3):
        try:
            raw = request_json(base_url, route, timeout, api_key=api_key, payload=payload)
            break
        except urllib.error.HTTPError as error:
            if api_key:
                raise RuntimeError(f"Xingchi {stage}: HTTP {error.code}. {xingchi_error_hint(error)}") from None
            detail = error.read().decode("utf-8", errors="replace")
            (run_dir / f"{stage}_http_error_{attempt + 1}.txt").write_text(detail, encoding="utf-8")
            if error.code in (429, 502, 503, 504) and attempt < 2:
                delay = (2, 5)[attempt]
                print(f"HTTP {error.code}; thử lại sau {delay}s...", flush=True)
                time.sleep(delay)
                continue
            raise RuntimeError(f"HTTP {error.code}: {detail[:600]}") from error
        except urllib.error.URLError as error:
            if api_key:
                raise RuntimeError("Không kết nối được Xingchi. Kiểm tra Internet và trạng thái dịch vụ.") from None
            raise RuntimeError(f"Không kết nối được server: {error.reason}. Kiểm tra cửa sổ llama-server.") from error
    elapsed = time.perf_counter() - started
    save_json(run_dir / f"{stage}_raw.json", raw)
    if api_key:
        if raw.get("status") != "completed":
            reason = (raw.get("incomplete_details") or {}).get("reason")
            if reason == "max_output_tokens":
                raise ValueError("Xingchi hết giới hạn output. Thử --max-tokens 3000.")
            raise ValueError(f"Xingchi chưa hoàn tất ({raw.get('status')}). Xem phản hồi raw.")
        content = "".join(part["text"] for item in raw["output"] if item.get("type") == "message"
                          for part in item.get("content", []) if part.get("type") == "output_text")
    else:
        choice = raw["choices"][0]
        if choice.get("finish_reason") == "length":
            raise ValueError("Model hết giới hạn token trước khi kết thúc. Thử --max-tokens 2200.")
        content = choice["message"].get("content")
    result = parse_result(content)
    save_json(run_dir / f"{stage}.json", result)
    return result, {"seconds": round(elapsed, 2), "model": raw.get("model"), "usage": raw.get("usage")}


def call_xingchi_cli(model, prompt, run_dir, stage, timeout):
    executable = shutil.which("codex.exe") if os.name == "nt" else shutil.which("codex")
    if not executable:
        raise RuntimeError("Không tìm thấy Codex CLI trong PATH.")

    started = time.perf_counter()
    with TemporaryDirectory(prefix="bookquest-cli-") as temp_dir:
        output = Path(temp_dir) / "answer.txt"
        provider = ('model_providers.xingchi={name="Xingchi", wire_api="responses", '
                    f'base_url="{XINGCHI_URL}/v1", env_key="XINGCHI_API_KEY"' + '}')
        args = [executable, "-a", "never", "exec", "--ignore-user-config", "-p", "xingchi",
                "-c", 'model_provider="xingchi"', "-c", provider,
                "-c", 'web_search="disabled"', "-c", 'shell_environment_policy.inherit="none"',
                "--disable", "shell_tool", "--disable", "unified_exec", "-s", "read-only",
                "--ephemeral", "--skip-git-repo-check", "-C", temp_dir, "--json", "-o", str(output),
                "-m", model, "-"]
        result = subprocess.run(args, input=prompt, capture_output=True, cwd=temp_dir,
                                encoding="utf-8", errors="replace", timeout=timeout)
        if result.returncode or not output.is_file():
            # The CLI can print upstream request details on failure. Report only known markers.
            diagnostic = result.stdout + result.stderr
            markers = ("client_not_allowed", "401 Unauthorized", "403 Forbidden", "429 Too Many Requests")
            reason = next((marker for marker in markers if marker.lower() in diagnostic.lower()), None)
            raise RuntimeError(f"Codex CLI lượt {stage} dừng (mã {result.returncode})."
                               + (f" {reason}." if reason else " Kiểm tra profile xingchi và thử CLI trực tiếp."))
        content = output.read_text(encoding="utf-8")

    usage = None
    for line in result.stdout.splitlines():
        if line.startswith('{"type":"turn.completed"'):
            usage = json.loads(line).get("usage")
    # The key is passed in the inherited environment only, never in arguments or saved logs.
    key = os.environ["XINGCHI_API_KEY"].strip()
    content = content.replace(key, "[REDACTED]")
    (run_dir / f"{stage}_cli.txt").write_text(content, encoding="utf-8")
    parsed = parse_result(content)
    save_json(run_dir / f"{stage}.json", parsed)
    return parsed, {"seconds": round(time.perf_counter() - started, 2), "model": model, "usage": usage}


def write_report(path, title, paragraphs, quiz, timings, provider):
    paragraphs_html = "".join(f'<p><small>[{p["id"]}]</small> {escape(p["text"])}</p>' for p in paragraphs)
    options_html = "".join(f'<li>{escape(option)}</li>' for option in quiz["options"])
    answer = "ABCD"[quiz["correct_index"]]
    total = sum(t["seconds"] for t in timings.values())
    html = f'''<!doctype html><html lang="vi"><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1"><title>Demo đọc hiểu</title>
<style>body{{font:18px/1.7 system-ui;max-width:960px;margin:36px auto;padding:0 24px;background:#f7f5ef;color:#172b29}}
section{{background:white;padding:24px;border-radius:16px;margin:20px 0}}h1{{line-height:1.3}}small{{color:#62736f}}
li{{padding:8px}}summary{{cursor:pointer;font-weight:bold}}blockquote{{border-left:4px solid #338071;padding:12px}}
</style><h1>{escape(title)}</h1><p>{escape(provider)} · hai lượt AI · {total:.1f} giây gọi API</p>
<section>{paragraphs_html}</section><section><h2>{escape(quiz["question"])}</h2>
<ol type="A">{options_html}</ol><details><summary>Xem đáp án và bằng chứng</summary>
<p><b>Đáp án {answer}</b></p><p>{escape(quiz["explanation"])}</p>
<blockquote>[{quiz["evidence"]["paragraph"]}] {escape(quiz["evidence"]["quote"])}</blockquote></details></section>
<small>Code đã kiểm tra cấu trúc, trích dẫn nguyên văn và việc giữ đáp án giữa hai lượt.
Người trình bày vẫn cần kiểm tra ý nghĩa và tính duy nhất của đáp án. Đây là kết quả đã lưu, không gọi AI khi mở trang.</small></html>'''
    path.write_text(html, encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    source = parser.add_mutually_exclusive_group()
    source.add_argument("--story", choices=STORIES, default=None)
    source.add_argument("--file", type=Path, help="File .txt UTF-8; các đoạn cách nhau bằng dòng trống")
    parser.add_argument("--start-paragraph", type=int, default=1)
    parser.add_argument("--max-units", type=int, default=1500)
    parser.add_argument("--provider", choices=("local", "xingchi", "xingchi-cli"), default="local")
    parser.add_argument("--base-url", help="URL tùy chỉnh cho server local")
    parser.add_argument("--model", help="Model ID chính xác; mặc định lấy model đầu tiên do API trả về")
    parser.add_argument("--models-only", action="store_true", help="Chỉ lấy danh sách model, chưa sinh câu hỏi")
    parser.add_argument("--timeout", type=int, default=900)
    parser.add_argument("--max-tokens", type=int, default=1800)
    parser.add_argument("--prepare-only", action="store_true")
    parser.add_argument("--no-pause", action="store_true", help="Hiện đáp án ngay, dùng khi chạy tự động")
    args = parser.parse_args()
    if args.timeout < 1 or args.max_tokens < 1:
        parser.error("timeout và max-tokens phải lớn hơn 0")
    if args.models_only and args.prepare_only:
        parser.error("Chọn một trong --models-only và --prepare-only")
    if args.provider != "local" and args.base_url:
        parser.error("--base-url chỉ dùng với --provider local")
    use_cli = args.provider == "xingchi-cli"
    if use_cli and args.models_only:
        parser.error("Dùng --provider xingchi --models-only để liệt kê model của Xingchi.")
    api_key = None
    base_url = (args.base_url or "http://127.0.0.1:8080").rstrip("/")
    provider_name = "llama.cpp local"
    if args.provider != "local":
        base_url = XINGCHI_URL
        provider_name = "Xingchi qua Codex CLI" if use_cli else "Xingchi"
        if not args.prepare_only:
            api_key = os.environ.get("XINGCHI_API_KEY", "").strip()
            if not api_key:
                parser.error("Thiếu XINGCHI_API_KEY. Mở PowerShell mới hoặc nạp biến User vào phiên hiện tại.")
    if use_cli:
        model = args.model or XINGCHI_CLI_MODEL
    elif args.models_only or (not args.prepare_only and not args.model):
        try:
            ids = [item["id"] for item in request_json(base_url, "/v1/models", 20, api_key=api_key)["data"]]
        except urllib.error.HTTPError as error:
            parser.exit(1, f"{provider_name} /v1/models: HTTP {error.code}. {http_hint(error.code)}\n")
        except (OSError, ValueError, KeyError, TypeError):
            parser.exit(1, f"{provider_name} không trả danh sách model đọc được. Kiểm tra kết nối hoặc server.\n")
        if not ids:
            parser.exit(1, f"{provider_name} không trả model nào.\n")
        if args.models_only:
            print(f"{provider_name} /v1/models: OK")
            print("\n".join(ids))
            return 0
        model = ids[0]
    else:
        model = args.model
    title, filename = STORIES[args.story or "tre"]
    if args.file:
        title, source_path = args.file.stem, args.file
    else:
        source_path = HERE / "stories" / filename
    run_dir = HERE / "runs" / (datetime.now().strftime("%Y%m%d-%H%M%S") + "-" + uuid.uuid4().hex[:6])
    run_dir.mkdir(parents=True)
    print(f"Kết quả lưu tại: {run_dir}", flush=True)
    try:
        paragraphs, numbered = prepare_passage(source_path.read_text(encoding="utf-8-sig"), args.start_paragraph, args.max_units)
        (run_dir / "passage_numbered.txt").write_text(numbered, encoding="utf-8")
        save_json(run_dir / "paragraphs.json", paragraphs)
        print(f"{title}\nĐã đánh số {len(paragraphs)} đoạn.\n", flush=True)
        select_prompt = (HERE / "prompts/select.txt").read_text(encoding="utf-8") + "\nVĂN BẢN\n" + numbered
        (run_dir / "01_select_prompt.txt").write_text(select_prompt, encoding="utf-8")
        if args.prepare_only:
            print("Đã chuẩn bị văn bản và prompt lượt 1. Chưa gọi AI.")
            return 0
        print(f"Dịch vụ: {provider_name} | Model yêu cầu: {model}", flush=True)
        print("Lượt 1/2: chọn dữ kiện và bằng chứng...", flush=True)
        def generate(prompt, stage):
            if use_cli:
                return call_xingchi_cli(model, prompt, run_dir, stage, args.timeout)
            return call_model(base_url, model, prompt, run_dir, stage, args.timeout, args.max_tokens, api_key)

        selected, first = generate(select_prompt, "01_select")
        check_selection(selected, paragraphs)
        print(f"Đã đối chiếu trích dẫn đoạn {selected['evidence']['paragraph']}. {first['seconds']:.1f}s", flush=True)
        print(f"Câu hỏi dự kiến: {selected['question']}\n", flush=True)
        generate_prompt = ((HERE / "prompts/generate.txt").read_text(encoding="utf-8")
                           + "\nDỮ KIỆN ĐÃ CHỌN\n" + json.dumps(selected, ensure_ascii=False)
                           + "\nVĂN BẢN\n" + numbered)
        (run_dir / "02_generate_prompt.txt").write_text(generate_prompt, encoding="utf-8")
        print("Lượt 2/2: kiểm tra dữ kiện và tạo bốn lựa chọn...", flush=True)
        quiz, second = generate(generate_prompt, "02_generate")
        check_quiz(quiz, selected, paragraphs)
        timings = {"select": first, "generate": second}
        save_json(run_dir / "result.json", {"title": title, "source_file": str(source_path.resolve()), "provider": args.provider,
                  "selection": selected, "quiz": quiz, "timings": timings,
                  "checks": "Cấu trúc + trích dẫn + giữ answer_span; chưa chứng minh độ đúng ngữ nghĩa."})
        write_report(run_dir / "demo.html", title, paragraphs, quiz, timings, provider_name)
        print(f"\n{quiz['question']}")
        for letter, option in zip("ABCD", quiz["options"]):
            print(f"{letter}. {option}")
        print(f"\nHai lượt: {first['seconds'] + second['seconds']:.1f}s. Lượt 2: {second['seconds']:.1f}s.")
        print(f"Mở để trình chiếu: {run_dir / 'demo.html'}")
        if not args.no_pause and sys.stdin.isatty():
            input("Nhấn Enter để xem đáp án và bằng chứng...")
        print(f"Đáp án: {'ABCD'[quiz['correct_index']]}\n{quiz['explanation']}")
        print(f"Bằng chứng [{quiz['evidence']['paragraph']}]: {quiz['evidence']['quote']}")
        print("Cần đọc lại để xác nhận chỉ có một đáp án đúng. Code không tự chứng minh được điều này.")
        return 0
    except subprocess.TimeoutExpired:
        (run_dir / "error.txt").write_text("Codex CLI vượt thời gian chờ.", encoding="utf-8")
        print(f"DỪNG: Codex CLI vượt {args.timeout}s ở một lượt. Xem log tại {run_dir}", file=sys.stderr)
        return 1
    except (OSError, ValueError, RuntimeError, KeyError, TypeError, IndexError) as error:
        (run_dir / "error.txt").write_text(str(error), encoding="utf-8")
        print(f"DỪNG: {error}\nChưa có kết quả đạt kiểm tra. Xem log tại {run_dir}", file=sys.stderr)
        return 1
    except KeyboardInterrupt:
        print("\nĐã hủy. Nếu server còn xử lý, đợi hoặc Ctrl+C trong cửa sổ server.")
        return 130


if __name__ == "__main__":
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    raise SystemExit(main())
